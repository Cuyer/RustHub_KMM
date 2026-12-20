package pl.cuyer.rusthub.data.network.electricity

import pl.cuyer.rusthub.data.network.electricity.mapper.toStorageCatalog
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageContainerDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageItemDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityStorageResponseDto
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ElectricityStorageMapperTest {

    private fun containers(vararg dto: ElectricityStorageContainerDto) =
        ElectricityStorageResponseDto(containers = dto.toList()).toStorageCatalog().containers

    private fun items(vararg dto: ElectricityStorageItemDto) =
        ElectricityStorageResponseDto(items = dto.toList()).toStorageCatalog().items

    private fun categoryOf(thedome: String): String? =
        items(ElectricityStorageItemDto(id = 1, shortName = "x", categories = listOf(thedome)))
            .getValue("x").category

    @Test
    fun `a container needs a short name and slots`() {
        val mapped = containers(
            ElectricityStorageContainerDto(id = 1, shortName = null, name = "A", slots = 12),
            ElectricityStorageContainerDto(id = 2, shortName = "box.none", slots = null),
            ElectricityStorageContainerDto(id = 3, shortName = "box.zero", slots = 0),
            ElectricityStorageContainerDto(
                id = 4,
                shortName = "box.wooden.large",
                name = "Large Wood Box",
                image = "https://cdn/box.webp",
                slots = 48,
                adaptorSockets = 4,
            ),
            ElectricityStorageContainerDto(id = 5, shortName = "furnace", name = "F", slots = 6),
        )

        assertEquals(
            mapOf(
                "box.wooden.large" to StorageContainer(
                    shortName = "box.wooden.large",
                    name = "Large Wood Box",
                    iconUrl = "https://cdn/box.webp",
                    slots = 48,
                    adaptorSockets = 4,
                ),
                // No adaptor_sockets: one.
                "furnace" to StorageContainer("furnace", "F", null, 6, 1),
            ),
            mapped,
        )
    }

    @Test
    fun `a missing stack size counts as one`() {
        val mapped = items(
            ElectricityStorageItemDto(id = 1, shortName = "a", stackSize = null),
            ElectricityStorageItemDto(id = 2, shortName = "b", stackSize = 0),
            ElectricityStorageItemDto(id = 3, shortName = "c", stackSize = 1000),
            ElectricityStorageItemDto(id = 4, shortName = null, stackSize = 1000),
        )

        assertEquals(listOf("a", "b", "c"), mapped.keys.toList())
        assertEquals(1, mapped.getValue("a").stackSize)
        assertEquals(1, mapped.getValue("b").stackSize)
        assertEquals(1000, mapped.getValue("c").stackSize)
    }

    @Test
    fun `thedome categories map to the game's category names`() {
        assertEquals("Weapon", categoryOf("Weapons"))
        assertEquals("Ammunition", categoryOf("Ammo"))
        assertEquals("Attire", categoryOf("Clothes"))
        assertEquals("Tool", categoryOf("Tools"))
        assertEquals("Component", categoryOf("Components"))
        assertEquals("Fun", categoryOf("Fun"))
        assertEquals("Items", categoryOf("Items"))
        assertEquals("Food", categoryOf("Food"))
        assertEquals("Medical", categoryOf("Medical"))
        assertEquals("Electrical", categoryOf("Electrical"))
        assertEquals("Construction", categoryOf("Construction"))
        assertEquals("Resources", categoryOf("Resources"))
        assertEquals("Misc", categoryOf("Misc"))
        assertEquals("Traps", categoryOf("Traps"))
        assertNull(categoryOf("World"))
        assertNull(categoryOf("Uncategorized"))
        assertNull(categoryOf("Spaceships"))
    }

    @Test
    fun `names fall back to the short name`() {
        val mappedItems = items(ElectricityStorageItemDto(id = 1, shortName = "wood"))
        val mappedContainers = containers(
            ElectricityStorageContainerDto(id = 2, shortName = "box.wooden", slots = 18),
        )

        assertEquals(StorageItem("wood", "wood", null, 1, null), mappedItems.getValue("wood"))
        assertEquals("box.wooden", mappedContainers.getValue("box.wooden").name)
    }
}
