package pl.cuyer.rusthub.presentation.features.farming

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.usecase.farming.DeleteCloneUseCase
import pl.cuyer.rusthub.domain.usecase.farming.ObserveClonesUseCase
import pl.cuyer.rusthub.domain.usecase.farming.SolveBreedingPlanUseCase
import pl.cuyer.rusthub.domain.usecase.farming.UpsertCloneUseCase
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class FarmingViewModel(
    private val observeClonesUseCase: ObserveClonesUseCase,
    private val upsertCloneUseCase: UpsertCloneUseCase,
    private val deleteCloneUseCase: DeleteCloneUseCase,
    private val solveBreedingPlanUseCase: SolveBreedingPlanUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    // Declared for parity with the other feature view models. No AnalyticsEvent
    // variant describes a breeding solve, so nothing is reported from here yet.
    private val analytics: AppAnalytics,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(FarmingState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var clonesJob: Job? = null
    private var solveJob: Job? = null

    /** Identifies the newest solve, so a cancelled one cannot write over it. */
    private var solveToken = 0

    init {
        observeClones()
    }

    fun onAction(action: FarmingAction) {
        when (action) {
            is FarmingAction.OnDraftSlotChange -> setDraftSlot(action.slot, action.gene)
            FarmingAction.OnClearDraft -> _state.update { it.copy(draft = emptyDraft()) }
            FarmingAction.OnAddDraft -> addDraft()
            is FarmingAction.OnRawInputChange -> setRawInput(action.value)
            FarmingAction.OnAddRawInput -> addRawInput()
            is FarmingAction.OnDeleteClone -> deleteClone(action.id)
            is FarmingAction.OnQuantityChange -> setQuantity(action.id, action.quantity)
            is FarmingAction.OnTargetPreset -> _state.update { it.copy(target = action.target) }
            is FarmingAction.OnTargetCountChange -> setTargetCount(action.gene, action.count)
            FarmingAction.OnCalculate -> calculate()
            FarmingAction.OnCancelCalculation -> cancelCalculation()
            FarmingAction.OnSavePlanResult -> savePlanResult()
        }
    }

    private fun observeClones() {
        clonesJob?.cancel()

        clonesJob = observeClonesUseCase()
            .onEach { clones ->
                _state.update { it.copy(clones = clones.toImmutableList(), isLoading = false) }
            }
            .catchAndLog {
                _state.update { it.copy(isLoading = false) }
                sendSnackbar(stringProvider.get(SharedRes.strings.error_unknown))
            }
            .launchIn(coroutineScope)
    }

    private fun setDraftSlot(slot: Int, gene: Gene?) {
        _state.update { state ->
            if (slot !in state.draft.indices) return@update state
            val draft = state.draft.toMutableList()
            draft[slot] = gene
            state.copy(draft = draft.toImmutableList())
        }
    }

    private fun addDraft() {
        val genes = _state.value.draft.filterNotNull()
        if (genes.size != Gene.SLOTS) return
        val genome = Genome(genes.toImmutableList())
        coroutineScope.launch {
            if (saveClone(genome, CloneSource.MANUAL)) {
                _state.update { it.copy(draft = emptyDraft()) }
            }
        }
    }

    private fun setRawInput(value: String) {
        _state.update { it.copy(rawInput = value, inputError = false) }
    }

    private fun addRawInput() {
        val genome = Genome.parseOrNull(_state.value.rawInput)
        if (genome == null) {
            _state.update { it.copy(inputError = true) }
            coroutineScope.launch {
                sendSnackbar(stringProvider.get(SharedRes.strings.invalid_gene_string))
            }
            return
        }
        coroutineScope.launch {
            if (saveClone(genome, CloneSource.MANUAL)) {
                _state.update { it.copy(rawInput = "", inputError = false) }
            }
        }
    }

    private fun deleteClone(id: String) {
        val removed = _state.value.clones.firstOrNull { it.id == id } ?: return
        coroutineScope.launch {
            runCatching {
                deleteCloneUseCase(id)
            }.onSuccess {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.clone_removed),
                        action = SnackbarAction(stringProvider.get(SharedRes.strings.undo)) {
                            restoreClone(removed)
                        },
                        duration = Duration.LONG,
                    )
                )
            }.onFailure { e ->
                e.rethrowIfCancellation()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun restoreClone(clone: CloneEntry) {
        coroutineScope.launch {
            runCatching {
                upsertCloneUseCase(clone)
            }.onFailure { e ->
                e.rethrowIfCancellation()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun setQuantity(id: String, quantity: Int) {
        val clone = _state.value.clones.firstOrNull { it.id == id } ?: return
        val bounded = quantity.coerceIn(1, CloneEntry.MAX_QUANTITY)
        if (bounded == clone.quantity) return
        coroutineScope.launch {
            runCatching {
                upsertCloneUseCase(clone.copy(quantity = bounded))
            }.onFailure { e ->
                e.rethrowIfCancellation()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun setTargetCount(gene: Gene, count: Int) {
        _state.update { state ->
            val target = state.target
            // A target may not ask for more genes than a plant has slots, so the
            // other two counts are what this one has left to grow into.
            val headroom = Gene.SLOTS - (target.total - target.countOf(gene))
            val bounded = count.coerceIn(0, headroom)
            val updated = when (gene) {
                Gene.GROWTH -> target.copy(growth = bounded)
                Gene.YIELD -> target.copy(yield = bounded)
                Gene.HARDINESS -> target.copy(hardiness = bounded)
                Gene.WATER, Gene.EMPTY -> target
            }
            state.copy(target = updated)
        }
    }

    private fun calculate() {
        val pool = _state.value.clones
        val target = _state.value.target
        solveJob?.cancel()
        // Cancellation is cooperative and the search only checks for it every
        // few thousand nodes, so a superseded solve can still emit one last
        // progress update after its replacement has cleared the field. Stamping
        // each solve lets late writes from the old one be dropped.
        val token = ++solveToken
        solveJob = coroutineScope.launch {
            _state.update { it.copy(isSolving = true, progress = null, plan = null) }
            runCatching {
                // The use case already runs the search on Dispatchers.Default.
                solveBreedingPlanUseCase(
                    pool = pool,
                    target = target,
                    onProgress = { progress ->
                        if (token == solveToken) {
                            _state.update { it.copy(progress = progress) }
                        }
                    },
                )
            }.onSuccess { plan ->
                // A solve cancelled after it returned but before this runs would
                // otherwise publish its plan over the newer one — and the result
                // interstitial keys off the plan, so it would advertise a stale
                // one too.
                if (token != solveToken) return@onSuccess
                _state.update { it.copy(isSolving = false, progress = null, plan = plan) }
                if (plan == null) {
                    sendSnackbar(stringProvider.get(SharedRes.strings.no_plan_found))
                }
            }.onFailure { e ->
                e.rethrowIfCancellation()
                if (token != solveToken) return@onFailure
                _state.update { it.copy(isSolving = false, progress = null) }
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun cancelCalculation() {
        solveJob?.cancel()
        solveJob = null
        _state.update { it.copy(isSolving = false, progress = null) }
    }

    private fun savePlanResult() {
        val genome = _state.value.plan?.finalGenome ?: return
        coroutineScope.launch { saveClone(genome, CloneSource.BRED) }
    }

    /** Returns whether the clone reached storage, so callers can keep the input. */
    private suspend fun saveClone(genome: Genome, source: CloneSource): Boolean {
        val createdAt = Clock.System.now().toEpochMilliseconds()
        return runCatching {
            upsertCloneUseCase(
                CloneEntry(
                    // Genome plus timestamp: the only way to collide is adding
                    // the same genome twice within a millisecond — a double tap,
                    // which is better collapsed into one row than duplicated.
                    id = "${genome.symbols}-$createdAt",
                    genome = genome,
                    source = source,
                    createdAt = createdAt,
                )
            )
        }.onSuccess {
            sendSnackbar(stringProvider.get(SharedRes.strings.clone_added))
        }.onFailure { e ->
            e.rethrowIfCancellation()
            sendSnackbar(errorMessage(e))
        }.isSuccess
    }

    private suspend fun sendSnackbar(message: String) {
        snackbarController.sendEvent(
            SnackbarEvent(message = message, duration = Duration.SHORT)
        )
    }

    private fun errorMessage(e: Throwable): String {
        return e.toUserMessage(stringProvider)
            ?: stringProvider.get(SharedRes.strings.error_unknown)
    }

    private fun emptyDraft(): ImmutableList<Gene?> =
        List<Gene?>(Gene.SLOTS) { null }.toImmutableList()
}
