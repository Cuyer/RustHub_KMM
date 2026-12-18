package pl.cuyer.rusthub.domain.model.electricity.sync

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan

/*
 * Plan JSON as sync sees it: text that passes through the server untouched, whatever schema
 * wrote it. The server keeps a plan as compact JSON and returns it byte for byte, so the
 * compact form below is what both sides compare.
 */

/** [text] as compact JSON (key order and number literals kept); null unless it is an object. */
fun canonicalPlanJson(text: String): String? = parseObject(text)?.toString()

/** 64-bit FNV-1a over the UTF-8 bytes of [canonical], as 16 lowercase hex digits. */
fun planHash(canonical: String): String {
    var hash = FNV_OFFSET_BASIS
    for (byte in canonical.encodeToByteArray()) {
        hash = (hash xor byte.toUByte().toULong()) * FNV_PRIME
    }
    return hash.toString(16).padStart(HASH_LENGTH, '0')
}

/** What the plans list shows of a plan, read from any schema version. */
data class PlanHeader(val name: String, val updatedAtMs: Long, val elementCount: Int)

/** Null when [json] is not an object with a string `name`. */
fun planHeaderOf(json: String): PlanHeader? {
    val root = parseObject(json) ?: return null
    val name = (root["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    return PlanHeader(
        name = name,
        updatedAtMs = (root["updatedAtMs"] as? JsonPrimitive)?.longOrNull ?: 0,
        elementCount = (root["elements"] as? JsonArray)?.size ?: 0,
    )
}

/** The same plan object under [id] and [name], compact; null unless [json] is an object. */
fun withIdAndName(json: String, id: String, name: String): String? {
    val root = parseObject(json) ?: return null
    val fields = LinkedHashMap<String, JsonElement>(root)
    fields["id"] = JsonPrimitive(id)
    fields["name"] = JsonPrimitive(name)
    return JsonObject(fields).toString()
}

/**
 * [format] applied to [name], with [name] shortened until the result fits
 * [ElectricityPlan.NAME_MAX_LENGTH], never inside a surrogate pair: the suffix always survives.
 */
fun conflictCopyName(name: String, format: (String) -> String): String {
    var base = name
    while (true) {
        val result = format(base)
        if (result.length <= ElectricityPlan.NAME_MAX_LENGTH || base.isEmpty()) return result
        var end = base.length - 1
        if (end > 0 && base[end - 1].isHighSurrogate()) end--
        base = base.substring(0, end).trimEnd()
    }
}

private fun parseObject(text: String): JsonObject? =
    try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

private val FNV_OFFSET_BASIS = 0xcbf29ce484222325uL
private const val FNV_PRIME = 0x100000001b3uL
private const val HASH_LENGTH = 16
