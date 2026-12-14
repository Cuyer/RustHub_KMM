package pl.cuyer.rusthub.domain.model.electricity

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/**
 * Remote Config's `ELECTRICITY_RULES` as rule overrides: a flat JSON object of numbers. Every
 * other value, and text that is not such an object, means no override, so a typo in the
 * console leaves the game value in place. [ElectricityRules.withOverrides] then drops what the
 * engine cannot run with. Never throws.
 */
fun parseRuleOverrides(json: String): Map<String, Double> {
    if (json.isBlank()) return emptyMap()
    val root = try {
        Json.parseToJsonElement(json)
    } catch (_: SerializationException) {
        return emptyMap()
    }
    if (root !is JsonObject) return emptyMap()
    return buildMap {
        for ((key, value) in root) {
            val number = (value as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
            if (number != null) put(key, number)
        }
    }
}
