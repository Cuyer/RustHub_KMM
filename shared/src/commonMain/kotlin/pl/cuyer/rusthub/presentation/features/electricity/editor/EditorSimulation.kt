package pl.cuyer.rusthub.presentation.features.electricity.editor

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.LevelSample
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationFrame
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.domain.usecase.electricity.ElectricitySimulationSession
import pl.cuyer.rusthub.domain.usecase.electricity.StartElectricitySimulationUseCase
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.CHART_WINDOW_HOURS
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastSchedule
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.SimulationChart
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.StoreKind
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.simulationChart
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.storeKinds
import kotlin.math.ceil
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ItemToken
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.flyTokens
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.industrialRoute
import kotlinx.collections.immutable.toImmutableSet
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.planVerdict
import kotlinx.collections.immutable.persistentSetOf

/**
 * The editor's simulation mode (doc §10.9; plan 3b rulings 3, 6, 7 and 9): one live run,
 * touched only on [engine], driven by the UI's frame ticks, and its forecasts. It writes the
 * editor's [state]: the run's readings and [ElectricityEditorState.simulation]. Every member
 * is called on the main thread.
 */
internal class EditorSimulation(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<ElectricityEditorState>,
    private val startSimulation: StartElectricitySimulationUseCase,
    private val computeDispatcher: CoroutineDispatcher,
    private val elapsedMs: () -> Long,
    /** Where a failed forecast is reported; the run goes on without one. */
    private val reportError: (Throwable) -> Unit,
) {
    /** The live run is touched by one thread at a time. */
    private val engine = computeDispatcher.limitedParallelism(1)
    private val schedule = ForecastSchedule(FORECAST_DEBOUNCE_MS)

    private var session: ElectricitySimulationSession? = null
    private var kinds: Map<String, StoreKind> = emptyMap()

    /** The plan the run started from: what item tokens find their pipes in. */
    private var runPlan: ElectricityPlan? = null

    /** The run's containers: a forecast finds when they empty, fill or meet a Max. */
    private var containerIds: Set<String> = emptySet()

    /** Each pipe route by conveyor, source and destination, found once per run. */
    private val routes = HashMap<Triple<String, String, String>, List<String>?>()

    /** The pipes of each conveyor's latest run that moved something. */
    private val lastRoutes = HashMap<String, Set<String>>()
    private var lastTokenId = 0L

    /** The run's samples from the last [CHART_WINDOW_HOURS], oldest first. */
    private val past = ArrayDeque<LevelSample>()
    private var forecastSamples: List<LevelSample> = emptyList()

    /**
     * After a restart the chart on screen stays until the new forecast lands: the restarted
     * past is a single point, which draws no line (owner, 2026-12-16).
     */
    private var holdChart = false

    /** The last log entry's id: ids only grow, so the log list keeps its keys. */
    private var lastLogId = 0L
    private var lastForecastFrom: Double? = null
    private var dirtySinceMs: Long? = null

    /** When the "forecasting" label went up, while it is up. */
    private var labelShownAtMs: Long? = null

    /** Real seconds ticked while a tick ran, for the next one (ruling 7). */
    private var pendingRealSeconds = 0.0

    private var startJob: Job? = null
    private var tickJob: Job? = null
    private var forecastJob: Job? = null
    private var debounceJob: Job? = null

    /** Bumped by start, restart and end, so work for an older run is dropped. */
    private var run = 0

    /** Simulation mode is on, or turning on. */
    val active: Boolean get() = state.value.simulation != null || startJob?.isActive == true

    fun start(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
        storage: StorageCatalog,
    ) {
        if (active) return
        val generation = ++run
        startJob = scope.launch {
            val (started, frame) = withContext(engine) {
                val created = startSimulation(plan, catalog, rules, storage)
                created to created.frame()
            }
            if (generation != run) return@launch
            session = started
            kinds = storeKinds(plan, catalog)
            runPlan = plan
            containerIds = plan.elements
                .filter { it.shortName in IndustrialParts.containers }
                .mapTo(HashSet()) { it.id }
            routes.clear()
            lastRoutes.clear()
            past.clear()
            past.addAll(frame.samples)
            forecastSamples = emptyList()
            holdChart = false
            lastForecastFrom = null
            dirtySinceMs = null
            labelShownAtMs = null
            pendingRealSeconds = 0.0
            state.update {
                it.copy(
                    readings = frame.readings,
                    simulation = SimulationUiState(
                        speed = START_SPEED,
                        raining = frame.raining,
                        clock = frame.clock,
                        actionKinds = started.actionKinds.toImmutableMap(),
                        log = newestFirst(started, frame.events, persistentListOf()),
                    ),
                )
            }
            maybeForecast()
        }
    }

    fun end() {
        run++
        listOf(startJob, tickJob, forecastJob, debounceJob).forEach { it?.cancel() }
        session = null
        past.clear()
        forecastSamples = emptyList()
        holdChart = false
        labelShownAtMs = null
        pendingRealSeconds = 0.0
        state.update { it.copy(simulation = null) }
    }

    fun onAction(action: ElectricityEditorAction) {
        val current = state.value.simulation ?: return
        when (action) {
            is ElectricityEditorAction.SimulationTick -> tick(action.realSeconds, current)
            is ElectricityEditorAction.SetSpeed -> updateUi { it.copy(speed = action.speed) }
            ElectricityEditorAction.TogglePause -> {
                if (!current.paused) pendingRealSeconds = 0.0
                // Paused, nothing flies: tokens in the air would keep the board redrawing.
                updateUi {
                    it.copy(
                        paused = !it.paused,
                        tokens = if (it.paused) it.tokens else persistentListOf(),
                    )
                }
            }
            ElectricityEditorAction.StepSimulation ->
                if (current.paused) onEngine(dirty = false) { it.step() }
            ElectricityEditorAction.RestartSimulation -> restart()
            is ElectricityEditorAction.SetRain ->
                onEngine(dirty = true) { it.act(PlayerAction.SetRain(action.raining)) }
            is ElectricityEditorAction.PlayerTap -> {
                val id = action.elementId
                val playerAction = when (current.actionKinds[id]) {
                    PlayerActionKind.TOGGLE -> PlayerAction.Toggle(id)
                    PlayerActionKind.PRESS -> PlayerAction.Press(id)
                    null -> return
                }
                onEngine(dirty = true) { it.act(playerAction) }
            }
            ElectricityEditorAction.ToggleSimulationPanel ->
                updateUi { it.copy(panelExpanded = !it.panelExpanded) }
            else -> Unit
        }
    }

    private fun tick(realSeconds: Double, current: SimulationUiState) {
        if (current.paused || !realSeconds.isFinite() || realSeconds <= 0.0) return
        pendingRealSeconds = (pendingRealSeconds + realSeconds).coerceAtMost(MAX_TICK_SECONDS)
        if (tickJob?.isActive == true) return
        val generation = run
        tickJob = scope.launch {
            while (pendingRealSeconds > 0.0) {
                val real = pendingRealSeconds
                pendingRealSeconds = 0.0
                val live = session ?: return@launch
                val speed = state.value.simulation?.speed ?: return@launch
                // Each chunk is its own turn on the engine, so a tap waits for one chunk at
                // most, not for a tick merged up to half a second.
                val chunks = ceil(real / TICK_CHUNK_SECONDS).toInt().coerceAtLeast(1)
                repeat(chunks) {
                    withContext(engine) { live.advance(real / chunks, speed) }
                    if (generation != run) return@launch
                }
                val frame = withContext(engine) { live.frame() }
                if (generation != run) return@launch
                show(frame)
            }
        }
    }

    /** Runs [change] on the live run, then shows the frame after it. */
    private fun onEngine(dirty: Boolean, change: (ElectricitySimulationSession) -> Unit) {
        val live = session ?: return
        val generation = run
        scope.launch {
            val frame = withContext(engine) {
                change(live)
                live.frame()
            }
            if (generation != run) return@launch
            if (dirty) markDirty()
            show(frame)
        }
    }

    private fun restart() {
        val live = session ?: return
        val generation = ++run
        listOf(tickJob, forecastJob, debounceJob).forEach { it?.cancel() }
        pendingRealSeconds = 0.0
        scope.launch {
            val frame = withContext(engine) {
                live.restart()
                live.frame()
            }
            if (generation != run) return@launch
            past.clear()
            past.addAll(frame.samples)
            forecastSamples = emptyList()
            lastForecastFrom = null
            dirtySinceMs = null
            // The chart and the verdict stay on screen until the new forecast replaces them,
            // so nothing blinks out and back (owner, 2026-12-16).
            holdChart = kinds.isNotEmpty()
            lastRoutes.clear()
            state.update {
                it.copy(
                    readings = frame.readings,
                    simulation = it.simulation?.copy(
                        clock = frame.clock,
                        raining = frame.raining,
                        log = newestFirst(live, frame.events, persistentListOf()),
                        activePipes = persistentSetOf(),
                        tokens = persistentListOf(),
                    ),
                )
            }
            maybeForecast()
        }
    }

    private fun show(frame: SimulationFrame) {
        val live = session ?: return
        past.addAll(frame.samples)
        val now = live.elapsedHours(frame.clock.gameSeconds)
        while (past.isNotEmpty() &&
            now - live.elapsedHours(past.first().gameSeconds) > CHART_WINDOW_HOURS
        ) {
            past.removeFirst()
        }
        val arrivals = tokensFor(frame.transfers)
        val moving = frame.readings.snapshot.elements
            .filterValues { it.conveyor?.lastMoved?.isNotEmpty() == true }
            .keys
        val activePipes = lastRoutes.filterKeys { it in moving }.values.flatten().toImmutableSet()
        val nowMs = elapsedMs()
        state.update {
            val simulation = it.simulation ?: return@update it
            it.copy(
                readings = frame.readings,
                simulation = simulation.copy(
                    clock = frame.clock,
                    raining = frame.raining,
                    chart = if (holdChart) simulation.chart else chartAt(frame.clock.gameSeconds),
                    log = withFrame(live, frame.events, frame.transfers, simulation.log),
                    activePipes = activePipes,
                    tokens = flyTokens(simulation.tokens, arrivals, nowMs).toImmutableList(),
                ),
            )
        }
        maybeForecast()
    }

    private fun chartAt(nowSeconds: Double): SimulationChart? {
        val live = session ?: return null
        if (kinds.isEmpty()) return null
        return simulationChart(past, forecastSamples, nowSeconds, live.elapsedHours)
    }

    /** A player action or rain change: the forecast is stale once the debounce has passed. */
    private fun markDirty() {
        if (kinds.isEmpty() && containerIds.isEmpty()) return
        dirtySinceMs = elapsedMs()
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(FORECAST_DEBOUNCE_MS)
            maybeForecast()
        }
    }

    private fun maybeForecast() {
        val live = session ?: return
        val now = state.value.simulation?.clock?.gameSeconds ?: return
        if (kinds.isEmpty() && containerIds.isEmpty()) return
        // A running forecast stays unless a newer action made it stale (newest wins).
        if (forecastJob?.isActive == true && dirtySinceMs == null) return
        if (!schedule.due(lastForecastFrom, now, dirtySinceMs, elapsedMs(), live.elapsedHours)) {
            return
        }
        forecastJob?.cancel()
        dirtySinceMs = null
        lastForecastFrom = now
        val generation = run
        forecastJob = scope.launch {
            // Most forecasts land within a frame or two: only a slow one shows the label.
            val label = launch {
                delay(FORECAST_LABEL_DELAY_MS)
                labelShownAtMs = elapsedMs()
                updateUi { it.copy(forecasting = true) }
            }
            val result = try {
                val job = withContext(engine) { live.forecastJob() }
                lastForecastFrom = job.fromGameSeconds
                withContext(computeDispatcher) { job.run() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                // An engine bug: reported, and the run goes on without a forecast rather
                // than with the label up and the chart held.
                reportError(failure)
                null
            }
            label.cancel()
            ensureActive()
            if (generation != run) return@launch
            forecastSamples = result?.samples.orEmpty()
            holdChart = false
            val verdict = result?.let { planVerdict(it, kinds, containerIds) }
            val verdictHour = verdict?.let { live.hourOfDay(it.atSeconds) }
            val chart = chartAt(state.value.simulation?.clock?.gameSeconds ?: now)
            updateUi { it.copy(verdict = verdict, verdictHour = verdictHour, chart = chart) }
            hideLabel()
        }
    }

    /** Takes the label down, once it has been up for [FORECAST_LABEL_MIN_MS]. */
    private suspend fun hideLabel() {
        val shownAt = labelShownAtMs ?: return
        delay(shownAt + FORECAST_LABEL_MIN_MS - elapsedMs())
        labelShownAtMs = null
        updateUi { it.copy(forecasting = false) }
    }

    private fun updateUi(change: (SimulationUiState) -> SimulationUiState) = state.update {
        it.copy(simulation = it.simulation?.let(change))
    }

    /** One token per move whose pipes the plan holds; each conveyor's run marks its pipes. */
    private fun tokensFor(transfers: List<ItemTransfer>): List<ItemToken> {
        val plan = runPlan ?: return emptyList()
        if (transfers.isEmpty()) return emptyList()
        val now = elapsedMs()
        val runPipes = HashMap<String, MutableSet<String>>()
        val tokens = transfers.mapNotNull { transfer ->
            val key = Triple(transfer.conveyorId, transfer.fromId, transfer.toId)
            // A move with no drawable path is remembered too, so it is looked up only once.
            val route = (if (key in routes) routes[key] else industrialRoute(plan, transfer))
                .also { routes[key] = it }
                ?: return@mapNotNull null
            runPipes.getOrPut(transfer.conveyorId) { HashSet() } += route
            ItemToken(++lastTokenId, route, transfer.item, now)
        }
        lastRoutes.putAll(runPipes)
        return tokens
    }

    /**
     * The frame's engine [events] and conveyor moves as log lines, newest first: a conveyor's
     * moves in one update are one line with its items summed, at its latest move, so a fast
     * run cannot crowd out the events, which keep their place in game time.
     */
    private fun withFrame(
        live: ElectricitySimulationSession,
        events: List<SimulationEvent>,
        transfers: List<ItemTransfer>,
        log: ImmutableList<SimulationLogEntry>,
    ): ImmutableList<SimulationLogEntry> {
        val runs = transfers.groupBy { it.conveyorId }.map { (conveyorId, moves) ->
            val moved = moves.groupBy { it.item }
                .map { (item, byItem) -> ItemAmount(item, byItem.sumOf { it.amount }) }
            val at = moves.maxOf { it.gameSeconds }
            SimulationEvent(at, conveyorId, SimulationEventType.MOVED) to moved
        }
        val lines = (events.map { it to emptyList<ItemAmount>() } + runs)
            .sortedBy { it.first.gameSeconds }
        if (lines.isEmpty()) return log
        val entries = lines.map { (event, moved) ->
            SimulationLogEntry(
                event = event,
                hourOfDay = live.hourOfDay(event.gameSeconds),
                id = ++lastLogId,
                moved = moved.toImmutableList(),
            )
        }.asReversed()
        return (entries + log).take(SIMULATION_LOG_LIMIT).toImmutableList()
    }

    private fun newestFirst(
        live: ElectricitySimulationSession,
        events: List<SimulationEvent>,
        log: ImmutableList<SimulationLogEntry>,
    ): ImmutableList<SimulationLogEntry> {
        if (events.isEmpty()) return log
        val entries = events.map {
            SimulationLogEntry(it, live.hourOfDay(it.gameSeconds), id = ++lastLogId)
        }.asReversed()
        return (entries + log).take(SIMULATION_LOG_LIMIT).toImmutableList()
    }

    private companion object {
        val START_SPEED = SimulationSpeed.X10

        /** A tick never counts more than this much real time (ruling 6). */
        const val MAX_TICK_SECONDS = 0.5

        /** The most real time one turn on the engine advances: a tick's usual length. */
        const val TICK_CHUNK_SECONDS = 0.1
        const val FORECAST_DEBOUNCE_MS = 300L

        /** How long a forecast runs before the "forecasting" label goes up. */
        const val FORECAST_LABEL_DELAY_MS = 400L

        /** How long the label stays up once shown, so it never flashes. */
        const val FORECAST_LABEL_MIN_MS = 500L
    }
}
