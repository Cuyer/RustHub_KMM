package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.cuyer.rusthub.data.electricity.engine.ForecastRunner
import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationClock
import pl.cuyer.rusthub.domain.model.electricity.SimulationFrame
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import kotlin.math.floor

/**
 * Simulation mode's live run of a plan (doc §10.9): played at a speed, stepped, restarted,
 * acted on, and read a frame at a time. Not thread-safe: one thread at a time touches it. A
 * [ForecastJob] is a copy, so it runs on any thread.
 */
class ElectricitySimulationSession(
    private val plan: ElectricityPlan,
    private val catalog: Map<String, ElectricityComponent>,
    private val rules: ElectricityRules,
    private val storage: StorageCatalog = StorageCatalog.Empty,
) {
    private var simulation = Simulation.create(plan, catalog, rules, storage = storage)

    /** The plan's clock, which a restart does not change: read on any thread. */
    private val clock = simulation.clock

    /** What a tap does on each part that takes a player action. */
    val actionKinds: Map<String, PlayerActionKind> = simulation.actionKinds()

    /**
     * In-game hours since the start for game seconds since the start. The plan's clock never
     * changes, so this works on any thread.
     */
    val elapsedHours: (Double) -> Double = clock::elapsedHours

    /**
     * Runs [realSeconds] of real time at [speed]. A tick never counts more than
     * [MAX_TICK_REAL_SECONDS], so a run coming back from the background does not jump.
     */
    fun advance(realSeconds: Double, speed: SimulationSpeed) {
        val real = realSeconds.coerceIn(0.0, MAX_TICK_REAL_SECONDS)
        if (real == 0.0) return
        val perRealSecond = when (speed) {
            SimulationSpeed.X1 -> 1.0
            SimulationSpeed.X10 -> 10.0
            SimulationSpeed.X60 -> 60.0
            SimulationSpeed.HOUR_PER_SECOND ->
                clock.gameSecondsPerHourAt(simulation.gameSeconds)
        }
        simulation.advanceSeconds(real * perRealSecond)
    }

    /** Runs one game second. */
    fun step() {
        simulation.advanceSeconds(1.0)
    }

    fun act(action: PlayerAction) {
        simulation.act(action)
    }

    /** A new run of the plan from its start time, its start levels and dry weather. */
    fun restart() {
        simulation = Simulation.create(plan, catalog, rules, storage = storage)
    }

    /** The run now, with the events and samples logged since the last frame. */
    fun frame(): SimulationFrame {
        val seconds = simulation.gameSeconds
        return SimulationFrame(
            readings = PlanReadings(simulation.snapshot(), ProblemFinder.find(simulation)),
            clock = SimulationClock(
                gameSeconds = seconds,
                hourOfDay = simulation.hourOfDay,
                day = floor((clock.startHour + clock.elapsedHours(seconds)) / HOURS_PER_DAY)
                    .toInt() + 1,
                night = clock.isNight(seconds),
            ),
            raining = simulation.raining,
            events = simulation.takeEvents(),
            samples = simulation.takeSamples(),
            transfers = simulation.takeTransfers(),
        )
    }

    /** The hour of day the run's clock shows at [gameSeconds], for the log and the verdict. */
    fun hourOfDay(gameSeconds: Double): Double =
        (clock.startHour + clock.elapsedHours(gameSeconds)).mod(HOURS_PER_DAY)

    /** A forecast from the run as it is now; the live run carries on untouched. */
    fun forecastJob(): ForecastJob = ForecastJob(simulation.copy())

    private companion object {
        const val MAX_TICK_REAL_SECONDS = 0.5
        const val HOURS_PER_DAY = 24.0
    }
}

/** One day-night cycle ahead of a copied run; [run] works on any thread. */
class ForecastJob internal constructor(private val start: Simulation) {
    val fromGameSeconds: Double = start.gameSeconds
    private var ran = false

    /**
     * Runs the forecast on the job's own copy, so only once. Once its coroutine is cancelled
     * it stops at the next checkpoint, about a game minute on.
     */
    suspend fun run(): ForecastResult {
        check(!ran) { "A forecast job runs once" }
        ran = true
        val context = currentCoroutineContext()
        return ForecastRunner.forecastOn(start) { context.ensureActive() }
    }
}
