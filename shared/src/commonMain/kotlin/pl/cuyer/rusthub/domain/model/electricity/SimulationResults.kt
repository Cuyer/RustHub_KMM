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
    /** A container's stacks, in slot order (doc §11.7); null for every other part. */
    val contents: List<SlotStack>? = null,
    /** What a conveyor moved last run or why it is idle (doc §11.7); null for other parts. */
    val conveyor: ConveyorReading? = null,
)

@Immutable
data class ItemAmount(val item: String, val amount: Int)

/** Why a conveyor moved nothing: the first that applies, in this order (doc §11.7). */
enum class ConveyorIdle {
    NO_POWER, OFF, NO_SOURCE, NO_DESTINATION, NOTHING_MATCHES, DESTINATION_FULL,
    LIMIT_REACHED,
}

/**
 * [lastMoved] is the last run's moves summed by item, in the order they moved; [idle] is null
 * after a run that moved something, and before the first run since the conveyor turned on.
 */
@Immutable
data class ConveyorReading(val lastMoved: List<ItemAmount>, val idle: ConveyorIdle?)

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

/** [MOVED] is the editor log's line for a conveyor run; the engine never logs it. */
enum class SimulationEventType {
    POWER_LOST, POWER_RESTORED, EMPTY, FULL, TRIGGERED, RELEASED,
    SWITCHED_ON, SWITCHED_OFF, RAIN_STARTED, RAIN_STOPPED, LIMIT_REACHED, MOVED,

    /** A furnace burnt its last wood and went out (doc §11.9). */
    OUT_OF_FUEL,

    /** A furnace had no room for what it made and went out (doc §11.9). */
    OVEN_FULL,
}

@Immutable
data class SimulationEvent(
    val gameSeconds: Double,
    val elementId: String?,
    val type: SimulationEventType,
    /** [SimulationEventType.LIMIT_REACHED]: the destination container. */
    val relatedId: String? = null,
    /** [SimulationEventType.LIMIT_REACHED]: the filter, by its place in the conveyor's list. */
    val filterIndex: Int? = null,
)

enum class PlanProblemType {
    UNKNOWN_ELEMENT, UNKNOWN_PORT, INVALID_WIRE, INPUT_UNCONNECTED,
    UNDERPOWERED, NON_ROOT_SOURCE, NO_FLUID_SOURCE, NOT_WORKING,

    /** A conveyor with no container on its input pipe (doc §10.13). */
    CONVEYOR_NO_SOURCE,

    /** A conveyor with no container on its output pipe (doc §10.13). */
    CONVEYOR_NO_DESTINATION,

    /** A container whose storage lists have not downloaded yet (doc §10.13). */
    LISTS_MISSING,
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
    /** When a wood furnace first goes out (doc §11.9); null for every other part. */
    val wentOut: OvenOut? = null,
)

/** A furnace that goes out at [atSeconds]: out of wood, or [full] with no room for its product. */
@Immutable
data class OvenOut(val atSeconds: Double, val full: Boolean)

/** When [conveyorId]'s filter [filterIndex] first stops moves to [destinationId] (§11.7). */
@Immutable
data class LimitForecast(
    val conveyorId: String,
    val destinationId: String,
    val filterIndex: Int,
    val atSeconds: Double,
)

@Immutable
data class ForecastResult(
    val samples: List<LevelSample>,
    val storages: List<StorageForecast>,
    val limits: List<LimitForecast> = emptyList(),
)
