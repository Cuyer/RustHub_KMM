package pl.cuyer.rusthub.domain.model.electricity

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class ElectricityPlan(
    val id: String,
    val name: String,
    // Always written: a plan saved without it would read as whatever CURRENT_SCHEMA is then.
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val schemaVersion: Int = CURRENT_SCHEMA,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val startHour: Double = 12.0,
    val elements: List<PlacedElement> = emptyList(),
    val wires: List<Wire> = emptyList(),
) {
    val isSupportedVersion: Boolean get() = schemaVersion <= CURRENT_SCHEMA

    companion object {
        const val CURRENT_SCHEMA = 1
    }
}

@Serializable
data class PlacedElement(
    val id: String,
    val shortName: String,
    val x: Float,
    val y: Float,
    val settings: ElementSettings = ElementSettings(),
)

@Serializable
data class ElementSettings(
    val label: String? = null,
    val branchAmount: Int? = null,
    val timerSeconds: Int? = null,
    val counterTarget: Int? = null,
    val rfFrequency: Int? = null,
    val switchedOn: Boolean = false,
    val waterSource: WaterSource? = null,
    val windPercent: Int? = null,
    val startLevelPercent: Int = 0,
)

@Serializable
enum class WaterSource { FRESH, SALT }

@Serializable
data class Wire(
    val id: String,
    val fromElementId: String,
    val fromPort: String,
    val toElementId: String,
    val toPort: String,
    val kind: IoKind,
    val color: WireColor? = null,
)

/** `WireTool.WireColour` without `Invisible` and `Count` (doc §6). */
@Serializable
enum class WireColor {
    GRAY, RED, GREEN, BLUE, YELLOW, PINK, PURPLE, ORANGE, WHITE, LIGHT_BLUE,
}

val ElectricityPlanJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}
