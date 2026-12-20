package pl.cuyer.rusthub.data.local.electricity

import database.ElectricityContainerEntity
import database.ElectricityItemEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import pl.cuyer.rusthub.domain.model.electricity.StorageItem

/**
 * The storage cache's own row formats, as [ComponentRecord] is for the catalog: neither the
 * network DTO nor the domain class, so either can change without breaking stored rows.
 */
@Serializable
internal data class ContainerRecord(
    val name: String,
    val iconUrl: String? = null,
    val slots: Int,
    val adaptorSockets: Int,
)

@Serializable
internal data class ItemRecord(
    val name: String,
    val iconUrl: String? = null,
    val stackSize: Int,
    val category: String? = null,
)

private val recordJson = Json { ignoreUnknownKeys = true }

internal fun StorageContainer.toEntity() = ElectricityContainerEntity(
    short_name = shortName,
    payload = recordJson.encodeToString(
        ContainerRecord.serializer(),
        ContainerRecord(name, iconUrl, slots, adaptorSockets),
    ),
)

internal fun StorageItem.toEntity() = ElectricityItemEntity(
    short_name = shortName,
    payload = recordJson.encodeToString(
        ItemRecord.serializer(),
        ItemRecord(name, iconUrl, stackSize, category),
    ),
)

/** Null for a row this version cannot read: it drops out, and the next refresh rewrites it. */
internal fun ElectricityContainerEntity.toContainerOrNull(): StorageContainer? {
    val record = readOrNull { recordJson.decodeFromString(ContainerRecord.serializer(), payload) }
        ?: return null
    return StorageContainer(
        short_name,
        record.name,
        record.iconUrl,
        record.slots,
        record.adaptorSockets,
    )
}

internal fun ElectricityItemEntity.toItemOrNull(): StorageItem? {
    val record = readOrNull { recordJson.decodeFromString(ItemRecord.serializer(), payload) }
        ?: return null
    return StorageItem(short_name, record.name, record.iconUrl, record.stackSize, record.category)
}

private inline fun <T> readOrNull(read: () -> T): T? = try {
    read()
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
