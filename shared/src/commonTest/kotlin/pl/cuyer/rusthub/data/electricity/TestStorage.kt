package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import pl.cuyer.rusthub.domain.model.electricity.StorageItem

/** The four stage 1 containers and ten items, with their slots and stack sizes (2026-12-20). */
object TestStorage {
    val catalog = StorageCatalog(
        containers = listOf(
            StorageContainer("box.wooden", "Wood Storage Box", null, 18, 2),
            StorageContainer("box.wooden.large", "Large Wood Box", null, 48, 4),
            StorageContainer("furnace", "Furnace", null, 6, 1),
            StorageContainer("furnace.large", "Large Furnace", null, 17, 4),
            StorageContainer("electric.furnace", "Electric Furnace", null, 5, 2),
        ).associateBy { it.shortName },
        items = listOf(
            resource("wood", "Wood", 1000),
            resource("stones", "Stones", 1000),
            resource("metal.ore", "Metal Ore", 1000),
            resource("sulfur.ore", "Sulfur Ore", 1000),
            resource("hq.metal.ore", "High Quality Metal Ore", 100),
            resource("metal.fragments", "Metal Fragments", 1000),
            resource("sulfur", "Sulfur", 1000),
            resource("metal.refined", "High Quality Metal", 100),
            resource("charcoal", "Charcoal", 1000),
            resource("scrap", "Scrap", 1000),
            StorageItem("gears", "Gears", null, 20, "Component"),
            StorageItem("techparts", "Tech Trash", null, 50, "Component"),
            StorageItem("rifle.ak", "Assault Rifle", null, 1, "Weapon"),
            StorageItem("ammo.rifle", "5.56 Rifle Ammo", null, 128, "Ammunition"),
        ).associateBy { it.shortName },
    )

    private fun resource(shortName: String, name: String, stackSize: Int) =
        StorageItem(shortName, name, null, stackSize, "Resources")
}
