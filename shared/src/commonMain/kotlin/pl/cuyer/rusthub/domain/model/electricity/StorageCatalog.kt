package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable

/** A container a Storage Adaptor fits (thedome `GET /items/storage`). */
@Immutable
data class StorageContainer(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val slots: Int,
    val adaptorSockets: Int,
)

/** Any item, as far as a conveyor filter and a container's contents need it. */
@Immutable
data class StorageItem(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val stackSize: Int,
    /** The game's ItemCategory name; null when thedome's category has none. */
    val category: String?,
)

/** The industrial parts' lists, keyed by short name. */
@Immutable
data class StorageCatalog(
    val containers: Map<String, StorageContainer> = emptyMap(),
    val items: Map<String, StorageItem> = emptyMap(),
) {
    val isEmpty: Boolean get() = containers.isEmpty() || items.isEmpty()

    companion object {
        val Empty = StorageCatalog()
    }
}
