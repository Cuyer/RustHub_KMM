package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable

/** One element's state; amounts are rW for power and ml for water. */
@Immutable
data class ElementReading(
    val input: Int,
    val output: Int,
    val needed: Int,
    val powered: Boolean,
    val on: Boolean,
    val levelPercent: Int?,
    val stored: Int?,
    /** Water this element makes (+) or uses (−) now, in ml per game-second (doc §10.1). */
    val waterPerSecond: Double = 0.0,
)

/**
 * What the whole plan makes and uses at one moment: the editor's summary strip (doc §10.1).
 * Power counts what root sources other than batteries send (a battery passes on stored
 * power) and the full demand of electric consumers that receive any; water adds makers and
 * users separately, both as positive ml per game-second.
 * [batteryPercent] is the charge of all batteries together, null without batteries, and
 * [batteryTrend] the sign of what they take in minus what they give out.
 */
@Immutable
data class PlanTotals(
    val generatedRw: Int = 0,
    val usedRw: Int = 0,
    val waterInPerSecond: Double = 0.0,
    val waterOutPerSecond: Double = 0.0,
    val batteryPercent: Int? = null,
    val batteryTrend: Int = 0,
)

@Immutable
data class WireReading(val amount: Int)

@Immutable
data class SimulationSnapshot(
    val gameSeconds: Double,
    val hourOfDay: Double,
    val raining: Boolean,
    val elements: Map<String, ElementReading>,
    val wires: Map<String, WireReading>,
    val totals: PlanTotals = PlanTotals(),
)

/**
 * One conveyor run's moves of [item] from [fromId] to [toId], in items (doc §11.4); a run
 * merges its moves of one item between the same two containers.
 */
@Immutable
data class ItemTransfer(
    val gameSeconds: Double,
    val conveyorId: String,
    val fromId: String,
    val toId: String,
    val item: String,
    val amount: Int,
)

enum class SimulationEventType {
    POWER_LOST, POWER_RESTORED, EMPTY, FULL, TRIGGERED, RELEASED,
    SWITCHED_ON, SWITCHED_OFF, RAIN_STARTED, RAIN_STOPPED,
}

@Immutable
data class SimulationEvent(
    val gameSeconds: Double,
    val elementId: String?,
    val type: SimulationEventType,
)

enum class PlanProblemType {
    UNKNOWN_ELEMENT, UNKNOWN_PORT, INVALID_WIRE, INPUT_UNCONNECTED,
    UNDERPOWERED, NON_ROOT_SOURCE, NO_FLUID_SOURCE, NOT_WORKING,
}

@Immutable
data class PlanProblem(
    val type: PlanProblemType,
    val elementId: String? = null,
    val wireId: String? = null,
)

@Immutable
sealed interface PlayerAction {
    @Immutable
    data class Toggle(val elementId: String) : PlayerAction
    @Immutable
    data class Press(val elementId: String) : PlayerAction
    @Immutable
    data class SetRain(val raining: Boolean) : PlayerAction
}

/** What a tap on a part does in simulation mode: the [PlayerAction] it takes. */
enum class PlayerActionKind { TOGGLE, PRESS }

@Immutable
data class TimedAction(val frame: Long, val action: PlayerAction)

/**
 * Storage levels at [gameSeconds]: each store's percent, and the totals of all batteries'
 * charge and all water containers' content over their capacity, null without one.
 */
@Immutable
data class LevelSample(
    val gameSeconds: Double,
    val levels: Map<String, Int>,
    val batteryPercent: Int? = null,
    val waterPercent: Int? = null,
)

@Immutable
data class StorageForecast(
    val elementId: String,
    val minPercent: Int,
    val minAtSeconds: Double,
    val emptyAtSeconds: Double?,
    val fullAtSeconds: Double?,
)

@Immutable
data class ForecastResult(val samples: List<LevelSample>, val storages: List<StorageForecast>)
