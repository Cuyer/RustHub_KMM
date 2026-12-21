package pl.cuyer.rusthub.presentation.features.electricity.editor

import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_circuit_inserted
import pl.cuyer.rusthub.electricity_circuit_parts
import pl.cuyer.rusthub.electricity_circuit_parts_left_out
import pl.cuyer.rusthub.electricity_circuit_wires
import pl.cuyer.rusthub.electricity_copy_name
import pl.cuyer.rusthub.electricity_duplicate_failed
import pl.cuyer.rusthub.electricity_plan_removed
import pl.cuyer.rusthub.electricity_save_failed
import pl.cuyer.rusthub.electricity_undo
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.domain.usecase.electricity.DeleteElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DuplicateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityToursSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RenameElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SetElectricityTourSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.StartElectricitySimulationUseCase
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitInsert
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitInsertResult
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuits
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.plural
import kotlin.time.TimeSource
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import kotlinx.coroutines.flow.combine
import pl.cuyer.rusthub.domain.usecase.electricity.ContainerContents
import pl.cuyer.rusthub.domain.usecase.electricity.ContainerAdd
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.electricity_container_partial
import pl.cuyer.rusthub.electricity_container_refused
import pl.cuyer.rusthub.electricity_container_full
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.electricity_lists_failed
import pl.cuyer.rusthub.electricity_board_cleared

/**
 * The board editor (docs/electricity-planner.md §10). Every change goes through [edit], which
 * records an undo step, hands the plan to the [autosaver] and refreshes the readings; saves
 * go through the autosaver only. Simulation mode (§10.9) runs in [simulation]; while it is
 * on, the plan takes moves only.
 */
class ElectricityEditorViewModel(
    private val planId: String,
    private val getPlan: GetElectricityPlanUseCase,
    private val autosaver: ElectricityPlanAutosaver,
    private val renamePlan: RenameElectricityPlanUseCase,
    private val duplicatePlan: DuplicateElectricityPlanUseCase,
    private val deletePlan: DeleteElectricityPlanUseCase,
    private val observeCatalog: ObserveElectricityCatalogUseCase,
    private val observeStorage: ObserveElectricityStorageCatalogUseCase,
    private val readPlan: ReadElectricityPlanUseCase,
    startSimulation: StartElectricitySimulationUseCase,
    private val observeToursSeen: ObserveElectricityToursSeenUseCase,
    private val setTourSeen: SetElectricityTourSeenUseCase,
    private val analytics: AppAnalytics,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    /** Downloads the storage lists again, for the Industrial tab's "Try again". */
    private val refreshStorage: RefreshElectricityStorageCatalogUseCase,
    private val currentLanguage: () -> Language,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Milliseconds on a monotonic clock, for the forecast's debounce. */
    elapsedMs: () -> Long = monotonicMs(),
    /** Where a failure the editor recovers from is reported. */
    reportError: (Throwable) -> Unit = { CrashReporter.recordException(it) },
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ElectricityEditorState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value,
    )

    private val simulation = EditorSimulation(
        scope = coroutineScope,
        state = _state,
        startSimulation = startSimulation,
        computeDispatcher = computeDispatcher,
        elapsedMs = elapsedMs,
        reportError = reportError,
    )

    private val rules = ElectricityRules.Default
    private var history = EditHistory()
    private var readingsJob: Job? = null

    /** Set by an autosave failure, so a failing database shows one message, not one per edit. */
    private var saveFailureShown = false

    /** The player deleted this plan: nothing more happens here but leaving. */
    private var deleting = false

    /** Waits for a run to start, then asks for the simulation tour if it is unseen. */
    private var simulationTourJob: Job? = null

    init {
        coroutineScope.launch {
            autosaver.results
                .filter { it.planId == planId }
                .collect { onAutosaved(it.result) }
        }
        coroutineScope.launch {
            autosaver.open(planId)
            load()
        }
    }

    fun onAction(action: ElectricityEditorAction) {
        if (deleting) return
        if (action == ElectricityEditorAction.NavigateUp) return navigateUp()
        if (_state.value.status != EditorStatus.READY) return
        if (simulation.active && action.isEdit()) return
        when (action) {
            is ElectricityEditorAction.AddElement -> addElement(
                action.shortName,
                action.x,
                action.y,
            )
            is ElectricityEditorAction.MoveElement -> moveElement(action.id, action.x, action.y)
            is ElectricityEditorAction.DeleteElement -> edit {
                PlanEdits.deleteElement(it, action.id)
            }
            is ElectricityEditorAction.DuplicateElement -> edit {
                PlanEdits.duplicateElement(it, action.id)?.first
            }
            is ElectricityEditorAction.InsertCircuit -> insertCircuit(action.circuitId)
            ElectricityEditorAction.RetryStorageLists -> retryStorageLists()
            is ElectricityEditorAction.UpdateSettings -> edit {
                PlanEdits.updateSettings(it, action.id, action.settings)
            }
            is ElectricityEditorAction.AddContainerItems -> addToContainer(
                action.id,
                action.item,
                requested = action.amount,
            ) { shortName, contents, storage ->
                ContainerContents.add(
                    shortName,
                    contents,
                    action.item,
                    action.amount,
                    storage,
                    rules,
                )
            }
            is ElectricityEditorAction.FillContainer -> addToContainer(action.id, action.item) {
                    shortName, contents, storage ->
                ContainerContents.fill(shortName, contents, action.item, storage, rules)
            }
            is ElectricityEditorAction.Connect -> connect(action.a, action.b)
            is ElectricityEditorAction.TapPort -> tapPort(action.port)
            is ElectricityEditorAction.Refused ->
                _state.update { it.copy(rejection = action.reason) }
            is ElectricityEditorAction.DeleteWire -> edit { PlanEdits.deleteWire(it, action.id) }
            is ElectricityEditorAction.SetWireColor -> edit {
                PlanEdits.setWireColor(it, action.id, action.color)
            }
            is ElectricityEditorAction.SetStartHour -> setStartHour(action.hour)
            ElectricityEditorAction.Undo -> restore { history.undo(it) }
            ElectricityEditorAction.Redo -> restore { history.redo(it) }
            is ElectricityEditorAction.Rename -> rename(action.name)
            ElectricityEditorAction.Duplicate -> duplicate()
            ElectricityEditorAction.Clear -> clearBoard()
            ElectricityEditorAction.Delete -> delete()
            is ElectricityEditorAction.Select -> _state.update {
                it.copy(selection = action.selection.within(it.plan))
            }
            ElectricityEditorAction.ToggleWireMode -> _state.update {
                it.copy(wireMode = !it.wireMode, pendingPort = null)
            }
            ElectricityEditorAction.FitToView -> _state.update {
                it.copy(fitRequest = it.fitRequest + 1, fitElementIds = persistentSetOf())
            }
            is ElectricityEditorAction.FocusProblem -> focus(action.problem)
            ElectricityEditorAction.FocusConsumed -> _state.update {
                it.copy(focusElementId = null)
            }
            ElectricityEditorAction.RejectionShown -> _state.update { it.copy(rejection = null) }
            ElectricityEditorAction.StartSimulation -> beginSimulation()
            ElectricityEditorAction.EndSimulation -> endSimulation()
            is ElectricityEditorAction.SimulationTick,
            is ElectricityEditorAction.SetSpeed,
            ElectricityEditorAction.TogglePause,
            ElectricityEditorAction.StepSimulation,
            ElectricityEditorAction.RestartSimulation,
            is ElectricityEditorAction.SetRain,
            is ElectricityEditorAction.PlayerTap,
            ElectricityEditorAction.ToggleSimulationPanel -> simulation.onAction(action)
            ElectricityEditorAction.ShowTour -> showTour()
            ElectricityEditorAction.TourShown -> tourShown()
            is ElectricityEditorAction.TourFinished -> tourFinished(action.skipped)
            ElectricityEditorAction.Stop -> autosaver.flushAsync(planId)
            ElectricityEditorAction.NavigateUp -> Unit
        }
    }

    /**
     * What simulation mode does not offer (plan 3b ruling 4): adding, deleting, rewiring,
     * settings, the start time, undo and redo, and selecting, which opens the sheets. A move
     * stays allowed: it changes nothing in the run.
     */
    private fun ElectricityEditorAction.isEdit(): Boolean = when (this) {
        is ElectricityEditorAction.AddElement,
        is ElectricityEditorAction.DeleteElement,
        is ElectricityEditorAction.DuplicateElement,
        is ElectricityEditorAction.UpdateSettings,
        is ElectricityEditorAction.InsertCircuit,
        is ElectricityEditorAction.AddContainerItems,
        is ElectricityEditorAction.FillContainer,
        ElectricityEditorAction.Clear,
        is ElectricityEditorAction.Connect,
        is ElectricityEditorAction.TapPort,
        is ElectricityEditorAction.Refused,
        is ElectricityEditorAction.DeleteWire,
        is ElectricityEditorAction.SetWireColor,
        is ElectricityEditorAction.SetStartHour,
        ElectricityEditorAction.Undo,
        ElectricityEditorAction.Redo,
        is ElectricityEditorAction.Select,
        ElectricityEditorAction.ToggleWireMode,
        is ElectricityEditorAction.FocusProblem,
        ElectricityEditorAction.StartSimulation -> true
        else -> false
    }

    private fun beginSimulation() {
        val current = _state.value
        val plan = current.plan ?: return
        readingsJob?.cancel()
        _state.update {
            it.copy(
                engaged = true,
                selection = EditorSelection.None,
                wireMode = false,
                pendingPort = null,
                rejection = null,
            )
        }
        analytics.log(
            AnalyticsEvent.ElectricitySimulationStarted(
                speed = SimulationSpeed.X10.analyticsName,
                elementCount = plan.elements.size,
            ),
        )
        simulation.start(plan, current.catalog, rules, current.storage)
        offerSimulationTour()
    }

    /** Back to edit mode, with edit readings for the plan as it is now. */
    private fun endSimulation() {
        simulation.end()
        simulationTourJob?.cancel()
        _state.update {
            if (it.tour == ElectricityTour.SIMULATION) it.copy(tour = null) else it
        }
        refreshReadings(debounce = false)
    }

    /**
     * The editor tour, the first time a plan opens on this install: once the catalog is in, as
     * the tour's first step opens the palette, and only in edit mode.
     */
    private fun offerEditorTour() {
        coroutineScope.launch {
            _state.first { it.catalog.isNotEmpty() }
            if (ElectricityTour.EDITOR in observeToursSeen().first()) return@launch
            _state.update {
                if (it.tour == null && !simulation.active) {
                    it.copy(tour = ElectricityTour.EDITOR)
                } else {
                    it
                }
            }
        }
    }

    /**
     * The simulation tour, on the first run, once the run is on screen. An editor tour that
     * has not finished goes: its controls are gone in simulation mode, and it comes back at
     * the next open if it was never shown.
     */
    private fun offerSimulationTour() {
        _state.update { if (it.tour == ElectricityTour.EDITOR) it.copy(tour = null) else it }
        simulationTourJob?.cancel()
        simulationTourJob = coroutineScope.launch {
            if (ElectricityTour.SIMULATION in observeToursSeen().first()) return@launch
            _state.first { it.simulation != null }
            _state.update { it.copy(tour = ElectricityTour.SIMULATION) }
        }
    }

    /** "Show guide": the editor tour again. The menu offering it is gone while simulating. */
    private fun showTour() {
        if (simulation.active) return
        _state.update { it.copy(tour = ElectricityTour.EDITOR) }
    }

    /** Marked seen once on screen, so a tour cut short does not come back on its own. */
    private fun tourShown() {
        val tour = _state.value.tour ?: return
        coroutineScope.launch { setTourSeen(tour) }
    }

    private fun tourFinished(skipped: Boolean) {
        val tour = _state.value.tour ?: return
        _state.update { it.copy(tour = null) }
        analytics.log(
            AnalyticsEvent.ElectricityTourFinished(tour = tour.analyticsName, skipped = skipped),
        )
    }

    override fun onCleared() {
        autosaver.release(planId, discard = deleting)
        super.onCleared()
    }

    private suspend fun load() {
        val plan = when (val result = getPlan(planId)) {
            is PlanDecodeResult.Decoded -> result.plan
            is PlanDecodeResult.NewerSchema -> return setStatus(EditorStatus.NEWER_SCHEMA)
            PlanDecodeResult.Invalid -> return setStatus(EditorStatus.UNREADABLE)
            null -> return setStatus(EditorStatus.MISSING)
        }
        combine(observeCatalog(), observeStorage()) { io, storage -> io to storage }
            .collect { (io, storage) ->
                val components = IndustrialParts.withContainers(io, storage)
                val opening = _state.value.status == EditorStatus.LOADING
                _state.update {
                    it.copy(
                        status = if (opening) EditorStatus.READY else it.status,
                        plan = it.plan ?: plan,
                        catalog = components.associateBy(ElectricityComponent::shortName)
                            .toImmutableMap(),
                        palette = buildPalette(components).toImmutableList(),
                        storage = storage,
                        rules = rules,
                    )
                }
                if (opening) {
                    analytics.log(AnalyticsEvent.ElectricityPlanOpened(plan.elements.size))
                    offerEditorTour()
                }
                refreshReadings(debounce = !opening)
            }
    }

    private fun setStatus(status: EditorStatus) = _state.update { it.copy(status = status) }

    /** A position is all a move changes, and positions never change readings. */
    private fun moveElement(id: String, x: Float, y: Float) {
        if (!isFinite(x, y)) return
        edit(readings = false) { PlanEdits.moveElement(it, id, x, y) }
    }

    private fun setStartHour(hour: Double) {
        if (!hour.isFinite() || hour !in 0.0..<HOURS_PER_DAY) return
        edit { it.copy(startHour = hour) }
    }

    private fun addElement(shortName: String, x: Float, y: Float) {
        if (shortName !in _state.value.catalog || !isFinite(x, y)) return
        val settings = ElementSettingsSpec.defaults(shortName, rules)
        edit { PlanEdits.addElement(it, shortName, x, y, settings).first }
    }

    /**
     * Builds a ready-made circuit right of the plan as one undo step, fits the view to it and
     * offers Undo in a snackbar (doc §10.12). The snackbar's Undo acts only while the plan is
     * still the one the insert made, so it never takes back a later edit.
     */
    private fun insertCircuit(circuitId: String) {
        val circuit = ElectricityCircuits.byId(circuitId) ?: return
        val catalog = _state.value.catalog
        if (catalog.isEmpty()) return
        var inserted: CircuitInsertResult? = null
        edit { plan ->
            CircuitInsert.insert(plan, circuit, catalog, rules).also { inserted = it }.plan
        }
        val result = inserted ?: return
        val ids = result.elementIds.filterNotNull()
        // Every part was left out: the plan did not change, and there is nothing to undo.
        if (ids.isEmpty()) return
        val produced = _state.value.plan
        _state.update {
            it.copy(fitRequest = it.fitRequest + 1, fitElementIds = ids.toPersistentSet())
        }
        analytics.log(AnalyticsEvent.ElectricityCircuitInserted(circuit.id, result.partsLeftOut))
        val message = buildString {
            append(
                stringProvider.get(
                    SharedRes.strings.electricity_circuit_inserted,
                    stringProvider.get(circuit.name),
                    stringProvider.plural(
                        SharedRes.plurals.electricity_circuit_parts,
                        ids.size.toLong(),
                    ),
                    stringProvider.plural(
                        SharedRes.plurals.electricity_circuit_wires,
                        result.wiresAdded.toLong(),
                    ),
                ),
            )
            if (result.partsLeftOut > 0) {
                append(' ')
                append(
                    stringProvider.plural(
                        SharedRes.plurals.electricity_circuit_parts_left_out,
                        result.partsLeftOut.toLong(),
                    ),
                )
            }
        }
        val undo = SnackbarAction(stringProvider.get(SharedRes.strings.electricity_undo)) {
            if (_state.value.plan === produced) onAction(ElectricityEditorAction.Undo)
        }
        coroutineScope.launch {
            snackbarController.sendEvent(SnackbarEvent(message, undo, Duration.LONG))
        }
    }

    /** Empties the board as one undo step; its snackbar undoes only this, never a later edit. */
    private fun clearBoard() {
        val before = _state.value.plan ?: return
        if (before.elements.isEmpty() && before.wires.isEmpty()) return
        edit { it.copy(elements = emptyList(), wires = emptyList()) }
        val cleared = _state.value.plan
        val undo = SnackbarAction(stringProvider.get(SharedRes.strings.electricity_undo)) {
            if (_state.value.plan === cleared) onAction(ElectricityEditorAction.Undo)
        }
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    stringProvider.get(SharedRes.strings.electricity_board_cleared),
                    undo,
                    Duration.LONG,
                ),
            )
        }
    }

    /** Applies [change] as one undo step; a change that changes nothing is no step at all. */
    private fun edit(
        readings: Boolean = true,
        change: (ElectricityPlan) -> ElectricityPlan?,
    ) {
        val before = _state.value.plan ?: return
        val after = change(before)?.takeIf { it != before } ?: return
        history = history.record(before)
        show(after, readings)
    }

    private fun restore(step: (ElectricityPlan) -> Pair<EditHistory, ElectricityPlan>?) {
        val current = _state.value.plan ?: return
        val (next, restored) = step(current) ?: return
        history = next
        // Rename is no undo step: the plan keeps the name it has now.
        show(restored.copy(name = current.name), readings = true)
    }

    private fun show(plan: ElectricityPlan, readings: Boolean) {
        _state.update {
            it.copy(
                plan = plan,
                selection = it.selection.within(plan),
                pendingPort = it.pendingPort?.takeIf { port ->
                    plan.elements.any { element -> element.id == port.elementId }
                },
                rejection = null,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                engaged = true,
            )
        }
        autosaver.schedule(plan)
        if (readings) refreshReadings()
    }

    private fun connect(a: PortRef, b: PortRef) {
        val current = _state.value
        val plan = current.plan ?: return
        when (val result = PlanEdits.connect(plan, current.catalog, a, b)) {
            is ConnectResult.Rejected -> _state.update { it.copy(rejection = result.reason) }
            is ConnectResult.Connected -> edit { result.plan }
        }
    }

    private fun tapPort(port: PortRef) {
        val current = _state.value
        val plan = current.plan ?: return
        if (!current.wireMode) return
        val pending = current.pendingPort
        when {
            pending == port -> _state.update { it.copy(pendingPort = null) }
            pending != null -> {
                _state.update { it.copy(pendingPort = null) }
                connect(pending, port)
            }
            else -> {
                val refusal = PlanEdits.checkPort(plan, current.catalog, port)
                _state.update {
                    if (refusal == null) {
                        it.copy(pendingPort = port, rejection = null)
                    } else {
                        it.copy(rejection = refusal)
                    }
                }
            }
        }
    }

    private fun focus(problem: PlanProblem) {
        val plan = _state.value.plan ?: return
        val elementId = problem.elementId
        val wireId = problem.wireId
        val (focused, selection) = when {
            elementId != null -> elementId to EditorSelection.Element(elementId)
            wireId != null -> {
                val wire = plan.wires.firstOrNull { it.id == wireId } ?: return
                wire.fromElementId to EditorSelection.Wire(wire.id)
            }
            else -> return
        }
        _state.update { it.copy(focusElementId = focused, selection = selection.within(plan)) }
    }

    private fun refreshReadings(debounce: Boolean = true) {
        readingsJob?.cancel()
        val current = _state.value
        val plan = current.plan ?: return
        if (current.status != EditorStatus.READY) return
        // The live run owns the readings while simulation mode is on.
        if (simulation.active) return
        val catalog = current.catalog
        val storage = current.storage
        val rules = rules
        readingsJob = coroutineScope.launch {
            if (debounce) delay(READINGS_DEBOUNCE_MS)
            val readings = withContext(computeDispatcher) {
                readPlan(plan, catalog, rules, storage)
            }
            // A newer edit cancelled this run while it computed: its readings are stale.
            ensureActive()
            _state.update { it.copy(readings = readings) }
        }
    }

    private fun rename(name: String) {
        coroutineScope.launch {
            autosaver.flush(planId)
            when (renamePlan(planId, name)) {
                PlanWriteResult.SAVED -> {
                    val stored = ElectricityPlan.normalizeName(name) ?: return@launch
                    _state.update { it.copy(plan = it.plan?.copy(name = stored)) }
                }
                PlanWriteResult.GONE -> planGone()
                PlanWriteResult.REFUSED -> Unit
                PlanWriteResult.FAILED -> showSnackbar(SharedRes.strings.electricity_save_failed)
            }
        }
    }

    private fun duplicate() {
        val name = _state.value.plan?.name ?: return
        coroutineScope.launch {
            autosaver.flush(planId)
            val copyName = stringProvider.get(SharedRes.strings.electricity_copy_name, name)
            val copy = duplicatePlan(planId, copyName)
            if (copy != null) {
                analytics.log(
                    AnalyticsEvent.ElectricityPlanCreated(
                        AnalyticsEvent.ElectricityPlanCreated.SOURCE_DUPLICATE,
                    ),
                )
                _uiEvent.send(UiEvent.Navigate(ElectricityEditor(copy.id)))
            } else {
                showSnackbar(SharedRes.strings.electricity_duplicate_failed)
            }
        }
    }

    private fun delete() {
        deleting = true
        autosaver.discard(planId)
        readingsJob?.cancel()
        simulation.end()
        coroutineScope.launch {
            deletePlan(planId)
            _uiEvent.send(UiEvent.NavigateUp)
        }
    }

    private fun navigateUp() {
        autosaver.flushAsync(planId)
        _uiEvent.trySend(UiEvent.NavigateUp)
    }

    private suspend fun onAutosaved(result: PlanWriteResult) {
        if (deleting) return
        when (result) {
            PlanWriteResult.SAVED -> saveFailureShown = false
            PlanWriteResult.GONE -> planGone()
            PlanWriteResult.FAILED -> if (!saveFailureShown) {
                saveFailureShown = true
                showSnackbar(SharedRes.strings.electricity_save_failed)
            }
            PlanWriteResult.REFUSED -> Unit
        }
    }

    /** The plan was deleted elsewhere: stop editing it and say so, once. */
    private suspend fun planGone() {
        if (_state.value.status == EditorStatus.MISSING) return
        autosaver.discard(planId)
        readingsJob?.cancel()
        simulation.end()
        setStatus(EditorStatus.MISSING)
        showSnackbar(SharedRes.strings.electricity_plan_removed)
    }

    /**
     * A container sheet's add (doc §10.13): the new start contents as one undo step, and a line
     * when the container refused the item or only part of it fit.
     */
    /**
     * Places [item] in container [id] as one undo step and says why when not all of it went
     * in: the container refuses it, has no room, or took only part of the [requested] amount.
     */
    private fun addToContainer(
        id: String,
        item: String,
        requested: Int? = null,
        place: (String, List<SlotStack>, StorageCatalog) -> ContainerAdd,
    ) {
        val current = _state.value
        val element = current.plan?.elements?.firstOrNull { it.id == id } ?: return
        val result = place(element.shortName, element.settings.contents, current.storage)
        if (result.added > 0) {
            edit {
                PlanEdits.updateSettings(
                    it,
                    id,
                    element.settings.copy(contents = result.contents),
                )
            }
        }
        val itemName = current.storage.items[item]?.name ?: item
        val containerName = current.catalog[element.shortName]?.name ?: element.shortName
        val message = when {
            result.refused -> stringProvider.get(
                SharedRes.strings.electricity_container_refused,
                containerName,
                itemName,
            )
            result.added == 0 -> stringProvider.get(SharedRes.strings.electricity_container_full)
            requested != null && result.added < requested -> stringProvider.get(
                SharedRes.strings.electricity_container_partial,
                result.added,
                itemName,
                requested - result.added,
            )
            else -> null
        }
        if (message != null) {
            coroutineScope.launch {
                snackbarController.sendEvent(SnackbarEvent(message, duration = Duration.SHORT))
            }
        }
    }

    /** The lists flow into the palette on their own once saved; only a failure is said. */
    private fun retryStorageLists() {
        coroutineScope.launch {
            if (refreshStorage(currentLanguage()) is Result.Error) {
                showSnackbar(SharedRes.strings.electricity_lists_failed)
            }
        }
    }

    private suspend fun showSnackbar(message: StringResource) {
        snackbarController.sendEvent(
            SnackbarEvent(message = stringProvider.get(message), duration = Duration.SHORT),
        )
    }

    private fun EditorSelection.within(plan: ElectricityPlan?): EditorSelection = when (this) {
        EditorSelection.None -> this
        is EditorSelection.Element ->
            if (plan?.elements?.any { it.id == id } == true) this else EditorSelection.None
        is EditorSelection.Wire ->
            if (plan?.wires?.any { it.id == id } == true) this else EditorSelection.None
    }

    private fun isFinite(x: Float, y: Float) = x.isFinite() && y.isFinite()

    private companion object {
        const val READINGS_DEBOUNCE_MS = 150L
        const val HOURS_PER_DAY = 24.0
    }
}

/** Milliseconds since this call, on a monotonic clock. */
private fun monotonicMs(): () -> Long {
    val start = TimeSource.Monotonic.markNow()
    return { start.elapsedNow().inWholeMilliseconds }
}
