package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Immutable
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

        /** In UTF-16 units, as Kotlin counts; Plan 4's backend caps shared names the same way. */
        const val NAME_MAX_LENGTH = 60

        /**
         * The name as stored and shown: whitespace runs, newlines included, folded into one
         * space and capped at [NAME_MAX_LENGTH] without leaving half a surrogate pair behind.
         * Null when nothing is left.
         */
        fun normalizeName(raw: String): String? {
            val folded = StringBuilder()
            var gap = false
            for (char in raw) {
                if (char.isWhitespace()) {
                    gap = folded.isNotEmpty()
                } else {
                    if (gap) folded.append(' ')
                    gap = false
                    folded.append(char)
                }
            }
            var end = minOf(folded.length, NAME_MAX_LENGTH)
            if (end < folded.length && folded[end - 1].isHighSurrogate()) end--
            return folded.substring(0, end).trimEnd().ifEmpty { null }
        }
    }
}

/** A fresh id for a plan, an element or a wire. */
@OptIn(ExperimentalUuidApi::class)
fun randomElectricityId(): String = Uuid.random().toString()

@Immutable
@Serializable
data class PlacedElement(
    val id: String,
    val shortName: String,
    val x: Float,
    val y: Float,
    val settings: ElementSettings = ElementSettings(),
)

@Immutable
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

@Immutable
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
    // An enum value from a newer app (a wire colour, a water source) reads as the field's
    // default instead of failing the whole plan; a field without a default still fails.
    coerceInputValues = true
}
