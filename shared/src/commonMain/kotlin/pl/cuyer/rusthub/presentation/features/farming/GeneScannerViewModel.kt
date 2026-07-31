package pl.cuyer.rusthub.presentation.features.farming

import dev.icerock.moko.permissions.DeniedAlwaysException
import dev.icerock.moko.permissions.DeniedException
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.RequestCanceledException
import dev.icerock.moko.permissions.camera.CAMERA
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.data.farming.GeneFrame
import pl.cuyer.rusthub.data.farming.GeneRecognizer
import pl.cuyer.rusthub.data.farming.GeneScan
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
import pl.cuyer.rusthub.domain.usecase.farming.UpsertCloneUseCase
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage

@OptIn(ExperimentalTime::class)
class GeneScannerViewModel(
    private val recognizer: GeneRecognizer,
    private val upsertCloneUseCase: UpsertCloneUseCase,
    private val permissionsController: PermissionsController,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(GeneScannerState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    /**
     * The single recognition allowed to be in flight, and the only throttle the
     * scanner has. A read takes far longer than the gap between camera frames,
     * so anything that queued them would fall further behind the camera with
     * every frame; while this job is active, frames are simply dropped.
     */
    private var recognizeJob: Job? = null

    init {
        checkPermission()
    }

    fun onAction(action: GeneScannerAction) {
        when (action) {
            GeneScannerAction.OnRequestPermission -> requestPermission()
            is GeneScannerAction.OnSlotChange -> setSlot(action.slot, action.gene)
            GeneScannerAction.OnRetake -> retake()
            GeneScannerAction.OnConfirm -> confirm()
            GeneScannerAction.OnResume -> checkPermission()
        }
    }

    /**
     * Called for every frame the camera analyser produces, so the common path
     * is three field reads and a return.
     */
    /**
     * Whether a frame would be looked at, without building one.
     *
     * Packing a frame costs a multi-megabyte array and a pass over every pixel,
     * so the camera must be able to ask before paying that — otherwise the whole
     * cost is spent on frames this drops anyway, at sensor rate, including all
     * the while a proposal sits frozen waiting on the player.
     */
    fun canAcceptFrame(): Boolean {
        val current = _state.value
        return current.isScanning &&
            !current.isSaving &&
            recognizeJob?.isActive != true
    }

    fun onFrame(frame: GeneFrame) {
        // A frozen proposal is waiting on the player, so there is nothing to
        // look for until they retake — and a save is already on its way out.
        if (!canAcceptFrame()) return
        recognizeJob = coroutineScope.launch {
            runCatching {
                // GeneRecognizer already moves the pixel work to Dispatchers.Default.
                recognizer.recognize(frame)
            }.onSuccess { scan ->
                // Any detected row freezes the shot, even one whose letters could
                // not all be read: the fill colours alone already tell the player
                // which slots are good, and an unread letter is one tap to fix.
                // A null result just means no row was in view, which is most
                // frames while the shot is still being lined up.
                _state.update { it.copy(diagnostics = recognizer.lastDiagnostics) }
                when (scan) {
                    is GeneScan.Panel -> freeze(scan.result)
                    is GeneScan.Batch -> freezeBatch(scan.genomes)
                    null -> Unit
                }
            }.onFailure { e ->
                e.rethrowIfCancellation()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun freezeBatch(genomes: ImmutableList<Genome>) {
        _state.update { state ->
            if (!state.isScanning) state else state.copy(batch = genomes)
        }
    }

    private fun freeze(result: GeneScanResult) {
        // The guard in onFrame is read before this job is dispatched, so re-check
        // here rather than let a read that started first overwrite a newer freeze.
        _state.update { state ->
            if (!state.isScanning) state else state.copy(result = result)
        }
    }

    private fun setSlot(slot: Int, gene: Gene) {
        _state.update { state ->
            val result = state.result ?: return@update state
            if (slot !in 0 until Gene.SLOTS) return@update state
            val slots = result.slots.toMutableList()
            slots[slot] = ScannedSlot(
                gene = gene,
                // The player naming the gene outranks everything the camera read
                // about that slot, including the fill colour it was read from.
                confidence = 1f,
                isBeneficial = gene.isBeneficial,
            )
            state.copy(result = GeneScanResult.of(slots))
        }
    }

    /** Dropping the proposal is the whole gesture — [onFrame] resumes on its own. */
    private fun saveBatch() {
        val genomes = _state.value.batch
        if (genomes.isEmpty() || _state.value.isSaving) return
        val createdAt = Clock.System.now().toEpochMilliseconds()
        coroutineScope.launch {
            _state.update { it.copy(isSaving = true) }
            runCatching {
                genomes.forEachIndexed { index, genome ->
                    upsertCloneUseCase(
                        CloneEntry(
                            id = "${genome.symbols}-${createdAt + index}",
                            genome = genome,
                            source = CloneSource.SCANNED,
                            createdAt = createdAt + index,
                        )
                    )
                }
            }.onSuccess {
                sendSnackbar(stringProvider.get(SharedRes.strings.clone_added))
                _uiEvent.send(UiEvent.NavigateUp)
            }.onFailure { e ->
                e.rethrowIfCancellation()
                _state.update { it.copy(isSaving = false) }
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun retake() {
        _state.update { it.copy(result = null, batch = persistentListOf()) }
    }

    private fun confirm() {
        val current = _state.value
        if (current.batch.isNotEmpty()) return saveBatch()
        val result = current.result ?: return
        if (current.isSaving) return
        val genome = result.genome
        if (genome == null) {
            coroutineScope.launch {
                sendSnackbar(stringProvider.get(SharedRes.strings.invalid_gene_string))
            }
            return
        }
        val createdAt = Clock.System.now().toEpochMilliseconds()
        coroutineScope.launch {
            _state.update { it.copy(isSaving = true) }
            runCatching {
                upsertCloneUseCase(
                    CloneEntry(
                        id = "${genome.symbols}-$createdAt",
                        genome = genome,
                        source = CloneSource.SCANNED,
                        createdAt = createdAt,
                    )
                )
            }.onSuccess {
                // isSaving stays set: the screen is leaving, and holding it keeps
                // a second tap from landing a duplicate on the way out.
                sendSnackbar(stringProvider.get(SharedRes.strings.clone_added))
                _uiEvent.send(UiEvent.NavigateUp)
            }.onFailure { e ->
                e.rethrowIfCancellation()
                _state.update { it.copy(isSaving = false) }
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun checkPermission() {
        coroutineScope.launch {
            runCatching {
                permissionsController.isPermissionGranted(Permission.CAMERA)
            }.onSuccess { granted ->
                _state.update { it.copy(isPermissionGranted = granted) }
            }.onFailure { e ->
                e.rethrowIfCancellation()
                // An unanswerable query lands the screen on its request prompt,
                // which is where the player recovers from a denial anyway.
                _state.update { it.copy(isPermissionGranted = false) }
            }
        }
    }

    private fun requestPermission() {
        coroutineScope.launch {
            try {
                permissionsController.providePermission(Permission.CAMERA)
                _state.update {
                    it.copy(isPermissionGranted = true, isPermissionDenied = false)
                }
            } catch (_: DeniedAlwaysException) {
                // The system dialog will not appear again, so settings is the
                // only route back to a working camera.
                denyPermission()
                permissionsController.openAppSettings()
            } catch (_: DeniedException) {
                denyPermission()
            } catch (_: RequestCanceledException) {
                denyPermission()
            } catch (e: Exception) {
                // Anything else means the request never reached the system at
                // all — an unbound controller being the likely cause. Left to
                // the three cases above it would vanish into the exception
                // handler and the button would appear to do nothing.
                e.rethrowIfCancellation()
                denyPermission()
                sendSnackbar(errorMessage(e))
            }
        }
    }

    private fun denyPermission() {
        _state.update { it.copy(isPermissionGranted = false, isPermissionDenied = true) }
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
}
