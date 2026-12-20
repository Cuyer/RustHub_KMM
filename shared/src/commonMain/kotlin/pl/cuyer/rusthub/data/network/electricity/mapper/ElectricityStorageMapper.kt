package pl.cuyer.rusthub.data.network.electricity.mapper

import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageContainerDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageItemDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageResponseDto
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import pl.cuyer.rusthub.domain.model.electricity.StorageItem

/** Both lists by short name, in response order; of two rows with one short name the first wins. */
fun ElectricityStorageResponseDto.toStorageCatalog(): StorageCatalog = StorageCatalog(
    containers = containers.mapNotNull { it.toContainerOrNull() }
        .distinctBy { it.shortName }
        .associateBy { it.shortName },
    items = items.mapNotNull { it.toItemOrNull() }
        .distinctBy { it.shortName }
        .associateBy { it.shortName },
)

/** Null without a short name or without slots: nothing could go in it. */
private fun ElectricityStorageContainerDto.toContainerOrNull(): StorageContainer? {
    val shortName = shortName?.takeIf { it.isNotBlank() } ?: return null
    val slots = slots?.takeIf { it > 0 } ?: return null
    return StorageContainer(
        shortName = shortName,
        name = name?.takeIf { it.isNotBlank() } ?: shortName,
        iconUrl = image,
        slots = slots,
        adaptorSockets = adaptorSockets?.takeIf { it > 0 } ?: 1,
    )
}

private fun ElectricityStorageItemDto.toItemOrNull(): StorageItem? {
    val shortName = shortName?.takeIf { it.isNotBlank() } ?: return null
    return StorageItem(
        shortName = shortName,
        name = name?.takeIf { it.isNotBlank() } ?: shortName,
        iconUrl = image,
        // A stack of at least one, so a container can always hold the item.
        stackSize = stackSize?.takeIf { it >= 1 } ?: 1,
        category = categories.firstOrNull()?.toGameCategory(),
    )
}

/** thedome's category as the game's `ItemCategory` name, which conveyor filters store. */
private fun String.toGameCategory(): String? = when (this) {
    "Weapons" -> "Weapon"
    "Ammo" -> "Ammunition"
    "Clothes" -> "Attire"
    "Tools" -> "Tool"
    "Components" -> "Component"
    "Fun", "Items", "Food", "Medical", "Electrical", "Construction", "Resources", "Misc",
    "Traps" -> this
    else -> null
}
