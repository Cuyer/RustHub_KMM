package pl.cuyer.rusthub.data.network.mapper

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import pl.cuyer.rusthub.domain.model.MechanicValue
import pl.cuyer.rusthub.domain.model.ReferenceMechanics

/** A malformed optional section must never prevent the core reference page from loading. */
fun JsonElement?.toReferenceMechanics(): ReferenceMechanics? {
    val source = this as? JsonObject ?: return null
    if (source.isEmpty()) return null
    return ReferenceMechanics(source.mapValues { (_, value) -> value.toMechanicValue() })
}

private fun JsonElement.toMechanicValue(): MechanicValue = when (this) {
    JsonNull -> MechanicValue.Absent
    is JsonObject -> MechanicValue.Fields(mapValues { (_, value) -> value.toMechanicValue() })
    is JsonArray -> MechanicValue.Entries(map { it.toMechanicValue() })
    is JsonPrimitive -> when {
        isString -> MechanicValue.Text(content)
        booleanOrNull != null -> MechanicValue.Flag(requireNotNull(booleanOrNull))
        else -> MechanicValue.Number(content)
    }
}
