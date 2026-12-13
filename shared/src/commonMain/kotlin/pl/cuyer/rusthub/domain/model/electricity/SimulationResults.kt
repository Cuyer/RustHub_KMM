package pl.cuyer.rusthub.domain.model.electricity

/** One element's state; amounts are rW for power and ml for water. */
data class ElementReading(
    val input: Int,
    val output: Int,
    val needed: Int,
    val powered: Boolean,
    val on: Boolean,
    val levelPercent: Int?,
    val stored: Int?,
)

data class WireReading(val amount: Int)

data class SimulationSnapshot(
    val gameSeconds: Double,
    val hourOfDay: Double,
    val raining: Boolean,
    val elements: Map<String, ElementReading>,
    val wires: Map<String, WireReading>,
)

enum class SimulationEventType {
    POWER_LOST, POWER_RESTORED, EMPTY, FULL, TRIGGERED, RELEASED,
    SWITCHED_ON, SWITCHED_OFF, RAIN_STARTED, RAIN_STOPPED,
}

data class SimulationEvent(
    val gameSeconds: Double,
    val elementId: String?,
    val type: SimulationEventType,
)

enum class PlanProblemType {
    UNKNOWN_ELEMENT, UNKNOWN_PORT, INVALID_WIRE, INPUT_UNCONNECTED,
    UNDERPOWERED, NON_ROOT_SOURCE, NO_FLUID_SOURCE, NOT_WORKING,
}

data class PlanProblem(
    val type: PlanProblemType,
    val elementId: String? = null,
    val wireId: String? = null,
)

sealed interface PlayerAction {
    data class Toggle(val elementId: String) : PlayerAction
    data class Press(val elementId: String) : PlayerAction
    data class SetRain(val raining: Boolean) : PlayerAction
}

data class TimedAction(val frame: Long, val action: PlayerAction)

data class LevelSample(val gameSeconds: Double, val levels: Map<String, Int>)

data class StorageForecast(
    val elementId: String,
    val minPercent: Int,
    val minAtSeconds: Double,
    val emptyAtSeconds: Double?,
    val fullAtSeconds: Double?,
)

data class ForecastResult(val samples: List<LevelSample>, val storages: List<StorageForecast>)
