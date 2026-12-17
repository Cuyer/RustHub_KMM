package pl.cuyer.rusthub.presentation.features.farming

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.clone_added
import pl.cuyer.rusthub.clone_removed
import pl.cuyer.rusthub.clones_added
import pl.cuyer.rusthub.clones_added_with_rejects
import pl.cuyer.rusthub.clones_cleared
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.invalid_gene_string
import pl.cuyer.rusthub.no_plan_found
import pl.cuyer.rusthub.undo
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneStrings
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.ParsedGeneStrings
import pl.cuyer.rusthub.domain.usecase.farming.ClearClonesUseCase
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
import kotlin.time.TimeSource

@OptIn(ExperimentalTime::class)
class FarmingViewModel(
    private val observeClonesUseCase: ObserveClonesUseCase,
    private val upsertCloneUseCase: UpsertCloneUseCase,
    private val deleteCloneUseCase: DeleteCloneUseCase,
    private val clearClonesUseCase: ClearClonesUseCase,
    private val solveBreedingPlanUseCase: SolveBreedingPlanUseCase,
    private val analytics: AppAnalytics,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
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
    private var seeding = false

    init {
        observeClones()
    }

    fun onAction(action: FarmingAction) {
        when (action) {
            is FarmingAction.OnDraftSlotChange -> setDraftSlot(action.slot, action.gene)
            is FarmingAction.OnDraftGeneEntered -> enterDraftGene(action.gene)
            FarmingAction.OnDraftBackspace -> backspaceDraft()
            is FarmingAction.OnRawInputChange -> setRawInput(action.value)
            FarmingAction.OnAddRawInput -> addRawInput()
            is FarmingAction.OnDeleteClone -> deleteClone(action.id)
            FarmingAction.OnClearAllClones -> clearAllClones()
            is FarmingAction.OnCloneGeneCycle -> cycleCloneGene(action.id, action.slot)
            is FarmingAction.OnQuantityChange -> setQuantity(action.id, action.quantity)
            is FarmingAction.OnTargetPreset -> setTarget(action.target)
            is FarmingAction.OnTargetCountChange -> setTargetCount(action.gene, action.count)
            FarmingAction.OnCalculate -> calculate()
            FarmingAction.OnCancelCalculation -> cancelCalculation()
            FarmingAction.OnSavePlanResult -> savePlanResult()
            FarmingAction.SeedDemoClones -> seedDemoClones()
        }
    }

    private fun observeClones() {
        clonesJob?.cancel()

        clonesJob = observeClonesUseCase()
            .onEach { clones ->
                val current = _state.value
                // A plan is only valid for the pool it was solved against, so
                // editing the library retires it — and cancels a running solve,
                // which is already working from the stale pool.
                val poolChanged = current.clones.map { it.id to it.quantity } !=
                    clones.map { it.id to it.quantity }
                if (poolChanged && (current.plan != null || current.isSolving)) {
                    solveJob?.cancel()
                    solveJob = null
                    solveToken++
                }
                _state.update {
                    it.copy(
                        clones = clones.toImmutableList(),
                        isLoading = false,
                        plan = if (poolChanged) null else it.plan,
                        progress = if (poolChanged) null else it.progress,
                        isSolving = if (poolChanged) false else it.isSolving,
                        missingGenes = it.target.genesMissingFrom(clones.map { c -> c.genome })
                            .toImmutableList(),
                    )
                }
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

    /**
     * Writes [gene] into the first empty slot, and adds the clone once the sixth
     * lands.
     *
     * Naming a gene directly is one tap per slot where cycling through five
     * costs up to five, and a genome that took eighteen taps to enter now takes
     * six. Adding on the sixth is safe here in a way it was not for the cycling
     * chips: a tap on the pad *is* the final choice for that slot, where a tap on
     * a chip was only ever the next step of a cycle.
     */
    private fun enterDraftGene(gene: Gene) {
        val current = _state.value
        if (!current.canEnterGene) return
        val slot = current.draftCursor
        _state.update { state ->
            val draft = state.draft.toMutableList()
            draft[slot] = gene
            state.copy(draft = draft.toImmutableList())
        }
        // The draft is full exactly when there is no slot left to write into.
        if (!_state.value.canEnterGene) addDraft()
    }

    /**
     * Clears the slot the next tap would otherwise land after — the one before
     * the first empty slot, or the last when the draft is full.
     *
     * That is deliberately not "the rightmost filled slot". Tapping a chip clears
     * it, so the row can hold a gap in the middle, and the next named gene fills
     * that gap; backspace has to undo the same slot or it would delete work at
     * the far end of the row that the player never touched.
     */
    private fun backspaceDraft() {
        _state.update { state ->
            if (!state.canBackspace) return@update state
            val draft = state.draft.toMutableList()
            draft[state.draftCursor - 1] = null
            state.copy(draft = draft.toImmutableList())
        }
    }

    private fun addDraft() {
        val genes = _state.value.draft.filterNotNull()
        if (genes.size != Gene.SLOTS) return
        val genome = Genome(genes.toImmutableList())
        coroutineScope.launch {
            if (saveClones(listOf(genome))) {
                analytics.log(AnalyticsEvent.FarmingClonesAdded(METHOD_KEYPAD, count = 1))
                _state.update { it.copy(draft = emptyDraft()) }
            }
        }
    }

    /**
     * The field never adds on its own; that is what the add button is for.
     *
     * It used to add as soon as the text parsed to one complete genome, which
     * quietly made a list impossible to type: `GGGYYY;GGYYHX` was swallowed and
     * the field cleared on the sixth letter, before the `;` was ever reached.
     * The gene pad is the fast path for a single genome and still adds on its
     * sixth key press; the field is where a list is written, and a list is only
     * finished when the player says it is.
     */
    private fun setRawInput(value: String) {
        _state.update {
            it.copy(rawInput = value, inputError = false, input = GeneStrings.parse(value))
        }
    }

    /**
     * Store screenshots only: the screen sends this under the automation flag. Writes a
     * small clone library straight to storage (no snackbar, no analytics) when there is
     * none, and solves it once the library shows it, so the frame opens on a finished plan.
     * A library kept from an earlier run is solved as it is.
     */
    private fun seedDemoClones() {
        val current = _state.value
        if (seeding || current.isLoading || current.plan != null) return
        seeding = true
        coroutineScope.launch {
            if (current.clones.isNotEmpty()) {
                calculate()
                return@launch
            }
            val now = Clock.System.now().toEpochMilliseconds()
            val clones = DEMO_CLONES.mapIndexedNotNull { index, symbols ->
                val genome = Genome.parseOrNull(symbols) ?: return@mapIndexedNotNull null
                val createdAt = now - index
                CloneEntry(
                    id = "$symbols-$createdAt",
                    genome = genome,
                    quantity = 1,
                    source = CloneSource.MANUAL,
                    createdAt = createdAt,
                )
            }
            clones.forEach { upsertCloneUseCase(it) }
            _state.first { it.clones.size >= clones.size }
            calculate()
        }
    }

    private fun addRawInput() {
        val parsed = _state.value.input
        if (parsed.genomes.isEmpty()) {
            _state.update { it.copy(inputError = true) }
            coroutineScope.launch {
                sendSnackbar(stringProvider.get(SharedRes.strings.invalid_gene_string))
            }
            return
        }
        val added = _state.value.rawInput
        coroutineScope.launch {
            if (saveClones(parsed.genomes, parsed.rejected.size)) {
                analytics.log(
                    AnalyticsEvent.FarmingClonesAdded(METHOD_PASTE, parsed.genomes.size)
                )
                clearRawInput(added)
            }
        }
    }

    /**
     * Empties the field, but only if it still holds [added].
     *
     * The write is asynchronous and the field stays live throughout, so without
     * the check a genome typed while the previous one was being stored would be
     * wiped by that store completing.
     */
    private fun clearRawInput(added: String) {
        _state.update { state ->
            if (state.rawInput != added) {
                state
            } else {
                state.copy(rawInput = "", inputError = false, input = ParsedGeneStrings())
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

    /**
     * Clearing is offered with undo rather than a confirmation dialog, matching
     * how a single delete already behaves — the whole library is captured first
     * so the snackbar can put it back.
     */
    private fun clearAllClones() {
        val removed = _state.value.clones
        if (removed.isEmpty()) return
        coroutineScope.launch {
            runCatching {
                clearClonesUseCase()
            }.onSuccess {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.clones_cleared),
                        action = SnackbarAction(stringProvider.get(SharedRes.strings.undo)) {
                            restoreClones(removed)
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

    private fun restoreClones(clones: List<CloneEntry>) {
        coroutineScope.launch {
            runCatching {
                clones.forEach { upsertCloneUseCase(it) }
            }.onFailure { e ->
                e.rethrowIfCancellation()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    /**
     * Advances one slot of a saved clone to the next gene in the alphabet.
     *
     * Wraps rather than passing through empty: a stored genome always has all
     * six genes, so there is no blank state to land on.
     */
    private fun cycleCloneGene(id: String, slot: Int) {
        val clone = _state.value.clones.firstOrNull { it.id == id } ?: return
        if (slot !in 0 until Gene.SLOTS) return
        val genes = clone.genome.genes.toMutableList()
        genes[slot] = Gene.entries[(genes[slot].ordinal + 1) % Gene.entries.size]
        coroutineScope.launch {
            runCatching {
                upsertCloneUseCase(clone.copy(genome = Genome(genes.toImmutableList())))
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
        val target = _state.value.target
        // A target may not ask for more genes than a plant has slots, so the
        // other two counts are what this one has left to grow into.
        val headroom = Gene.SLOTS - (target.total - target.countOf(gene))
        val bounded = count.coerceIn(0, headroom)
        val updated = when (gene) {
            Gene.GROWTH -> target.copy(growth = bounded)
            Gene.YIELD -> target.copy(yield = bounded)
            Gene.HARDINESS -> target.copy(hardiness = bounded)
            Gene.WATER, Gene.EMPTY -> return
        }
        if (updated != target) setTarget(updated)
    }

    /**
     * A plan answers one target, so changing it retires the plan the same way
     * editing the clone pool does.
     */
    private fun setTarget(target: GeneTarget) {
        solveJob?.cancel()
        solveJob = null
        solveToken++
        _state.update { state ->
            state.copy(
                target = target,
                plan = null,
                progress = null,
                isSolving = false,
                missingGenes = target.genesMissingFrom(state.clones.map { it.genome })
                    .toImmutableList(),
            )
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
            val startedAt = TimeSource.Monotonic.markNow()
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
                // interstitial counts reveals, so it would count a stale one too.
                if (token != solveToken) return@onSuccess
                val revealId = if (plan != null) kotlin.random.Random.nextLong() else null
                _state.update {
                    it.copy(
                        isSolving = false,
                        progress = null,
                        plan = plan,
                        planRevealId = revealId,
                    )
                }
                // Logged only for a solve that survives to be shown, so a run
                // the player cancelled or superseded does not read as a plan
                // they were given.
                analytics.log(
                    AnalyticsEvent.FarmingPlanSolved(
                        poolSize = pool.size,
                        target = target.analyticsName(),
                        reachedTarget = plan?.reachesTarget == true,
                        generations = plan?.generations ?: 0,
                        durationMs = startedAt.elapsedNow().inWholeMilliseconds,
                    )
                )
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
        coroutineScope.launch { saveClones(listOf(genome), source = CloneSource.BRED) }
    }

    /**
     * Writes [genomes] to the library as one batch, and reports what landed.
     *
     * Folding the whole paste in memory first is not tidiness. The clone list
     * only refreshes when the database emits, so upserting in a loop would read
     * the same stale snapshot every time: duplicates within one paste would each
     * become a new row instead of a quantity, and two rows sharing an id built
     * from the same genome and the same millisecond would overwrite each other.
     *
     * Returns whether the write succeeded, so callers can keep the input on a
     * failure rather than clearing something that was never stored.
     */
    private suspend fun saveClones(
        genomes: List<Genome>,
        rejected: Int = 0,
        source: CloneSource = CloneSource.MANUAL,
    ): Boolean {
        if (genomes.isEmpty()) return false
        val now = Clock.System.now().toEpochMilliseconds()

        // Clones of one plant are interchangeable, so a genome the player
        // already has is another copy of that row rather than a second row —
        // and quantity is what the solver reads to allow planting two of the
        // same genome against a W/X.
        val added = linkedMapOf<String, Pair<Genome, Int>>()
        genomes.forEach { genome ->
            val (_, count) = added[genome.symbols] ?: (genome to 0)
            added[genome.symbols] = genome to count + 1
        }

        val existing = _state.value.clones.associateBy { it.genome.symbols }
        val entries = added.entries.mapIndexed { index, (symbols, entry) ->
            val (genome, copies) = entry
            val current = existing[symbols]
            // Stamped a millisecond apart and behind `now`, so the batch lands
            // in input order under a list sorted newest-first, and whatever is
            // added next still sits above all of it.
            val createdAt = now - index
            current?.copy(
                quantity = (current.quantity + copies).coerceAtMost(CloneEntry.MAX_QUANTITY)
            ) ?: CloneEntry(
                id = "$symbols-$createdAt",
                genome = genome,
                quantity = copies.coerceAtMost(CloneEntry.MAX_QUANTITY),
                source = source,
                createdAt = createdAt,
            )
        }

        return runCatching {
            entries.forEach { upsertCloneUseCase(it) }
        }.onSuccess {
            sendSnackbar(addedMessage(genomes.size, rejected))
        }.onFailure { e ->
            e.rethrowIfCancellation()
            sendSnackbar(errorMessage(e))
        }.isSuccess
    }

    private fun addedMessage(added: Int, rejected: Int): String = when {
        rejected > 0 -> stringProvider.get(
            SharedRes.strings.clones_added_with_rejects,
            added,
            rejected,
        )

        added == 1 -> stringProvider.get(SharedRes.strings.clone_added)
        else -> stringProvider.get(SharedRes.strings.clones_added, added)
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

    /**
     * A stable name for the target, so the presets stay comparable in reporting
     * even if their compositions are ever retuned. Anything the player built
     * with the steppers reports as `custom` rather than as its counts — the
     * useful question is whether the presets cover what people want.
     */
    private fun GeneTarget.analyticsName(): String = when (this) {
        GeneTarget.Temperate -> "temperate"
        GeneTarget.Cold -> "cold"
        GeneTarget.MaxYield -> "max_yield"
        GeneTarget.MaxGrowth -> "max_growth"
        else -> "custom"
    }

    private companion object {
        const val METHOD_KEYPAD = "keypad"
        const val METHOD_PASTE = "paste"
    }
}

/**
 * The library an automated run starts with. GGGYYX planted between YGGYHY and HYGYGY
 * becomes GGGYYY in one cross (two Y donors outweigh the X; every other slot ties or
 * keeps the middle plant's gene), so the plan reaches the Temperate target.
 */
private val DEMO_CLONES = listOf("GGGYYX", "YGGYHY", "HYGYGY", "GYYHWX", "XYGGHW", "WGHYYG")
