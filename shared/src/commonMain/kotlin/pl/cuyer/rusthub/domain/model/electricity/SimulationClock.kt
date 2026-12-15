package pl.cuyer.rusthub.domain.model.electricity

/**
 * Where a live run is in game time: [gameSeconds] since its start, the clock hour in [0, 24),
 * the day counted from 1 at the start, and whether it is night.
 */
data class SimulationClock(
    val gameSeconds: Double,
    val hourOfDay: Double,
    val day: Int,
    val night: Boolean,
)

/**
 * What a live run shows now: its readings and problems, the clock, the weather, and the events
 * and samples logged since the last frame.
 */
data class SimulationFrame(
    val readings: PlanReadings,
    val clock: SimulationClock,
    val raining: Boolean,
    val events: List<SimulationEvent>,
    val samples: List<LevelSample>,
)
