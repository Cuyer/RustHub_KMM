package pl.cuyer.rusthub.data.local.electricity

import database.ElectricityComponentEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection

/**
 * The catalog cache's own row format. It is neither the network DTO nor the domain class, so
 * either can change without breaking the rows already on the device.
 */
@Serializable
internal data class ComponentRecord(
    val name: String,
    val iconUrl: String? = null,
    val kinds: List<IoKind>,
    val consumption: Int? = null,
    val generation: Int? = null,
    val ports: List<PortRecord>,
)

@Serializable
internal data class PortRecord(val name: String, val input: Boolean, val kind: IoKind)

private val recordJson = Json { ignoreUnknownKeys = true }

internal fun ElectricityComponent.toEntity(): ElectricityComponentEntity {
    val record = ComponentRecord(
        name = name,
        iconUrl = iconUrl,
        kinds = kinds.toList(),
        consumption = consumption,
        generation = generation,
        ports = ports.map { PortRecord(it.name, it.direction == PortDirection.INPUT, it.kind) },
    )
    return ElectricityComponentEntity(
        short_name = shortName,
        payload = recordJson.encodeToString(ComponentRecord.serializer(), record),
    )
}

/**
 * Null for a row this version cannot read (say, a kind written by a newer app): the row drops
 * out of the palette instead of failing the whole catalog, and the next refresh rewrites it.
 */
internal fun ElectricityComponentEntity.toComponentOrNull(): ElectricityComponent? {
    val record = try {
        recordJson.decodeFromString(ComponentRecord.serializer(), payload)
    } catch (_: SerializationException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    return ElectricityComponent(
        shortName = short_name,
        name = record.name,
        iconUrl = record.iconUrl,
        kinds = record.kinds.toSet(),
        consumption = record.consumption,
        generation = record.generation,
        ports = record.ports.map { port ->
            val direction = if (port.input) PortDirection.INPUT else PortDirection.OUTPUT
            IoPort(port.name, direction, port.kind)
        },
    )
}
