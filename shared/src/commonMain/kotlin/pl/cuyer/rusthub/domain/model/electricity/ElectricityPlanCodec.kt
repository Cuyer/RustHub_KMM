package pl.cuyer.rusthub.domain.model.electricity

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** What a stored or shared plan turned out to be. */
sealed interface PlanDecodeResult {
    data class Decoded(val plan: ElectricityPlan) : PlanDecodeResult

    /** Saved by a newer app; Plans 3 and 4 show "update the app". */
    data class NewerSchema(val schemaVersion: Int) : PlanDecodeResult

    data object Invalid : PlanDecodeResult
}

/**
 * A plan's JSON, for Room rows and share links alike (spec §2, §6). [decode] reads the schema
 * version before anything else, so a plan from a newer app is refused by its version and never
 * half-read by this one.
 */
object ElectricityPlanCodec {
    /** Written with the lowest schema that holds the plan, so older apps open what they can. */
    fun encode(plan: ElectricityPlan): String = ElectricityPlanJson.encodeToString(
        ElectricityPlan.serializer(),
        plan.copy(schemaVersion = plan.requiredSchema()),
    )

    /** Never throws. */
    fun decode(json: String): PlanDecodeResult {
        val root = try {
            ElectricityPlanJson.parseToJsonElement(json)
        } catch (_: SerializationException) {
            return PlanDecodeResult.Invalid
        }
        if (root !is JsonObject) return PlanDecodeResult.Invalid
        val versionField = root["schemaVersion"] as? JsonPrimitive
        // Written as a number by every app version; a quoted "1" is someone else's JSON.
        val version = versionField?.takeUnless { it.isString }?.intOrNull
        // No schema below 1 ever existed, so later migrations can start from 1.
        if (version == null || version < 1) return PlanDecodeResult.Invalid
        if (version > ElectricityPlan.CURRENT_SCHEMA) return PlanDecodeResult.NewerSchema(version)
        return try {
            PlanDecodeResult.Decoded(
                ElectricityPlanJson.decodeFromJsonElement(ElectricityPlan.serializer(), root),
            )
        } catch (_: SerializationException) {
            PlanDecodeResult.Invalid
        } catch (_: IllegalArgumentException) {
            PlanDecodeResult.Invalid
        }
    }
}
