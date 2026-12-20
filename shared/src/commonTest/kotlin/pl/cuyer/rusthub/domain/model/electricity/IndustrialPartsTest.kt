package pl.cuyer.rusthub.domain.model.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.TestStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §11.2. */
class IndustrialPartsTest {
    private val adaptor = CatalogFixtures.storageAdaptor
    private val catalog = mapOf(adaptor.shortName to adaptor)

    @Test
    fun `containers carry the adaptor's ports and consumption under their own name and icon`() {
        val storage = StorageCatalog(
            containers = mapOf(
                "furnace" to StorageContainer("furnace", "Piec", "https://img/furnace.png", 6, 1),
            ),
            items = TestStorage.catalog.items,
        )

        val parts = IndustrialParts.containerComponents(storage, catalog)

        assertEquals(
            listOf(
                ElectricityComponent(
                    shortName = "furnace",
                    name = "Piec",
                    iconUrl = "https://img/furnace.png",
                    kinds = adaptor.kinds,
                    consumption = 1,
                    generation = null,
                    ports = adaptor.ports,
                ),
            ),
            parts,
        )
    }

    @Test
    fun `no adaptor in the catalog means no containers`() {
        val parts = IndustrialParts.containerComponents(
            TestStorage.catalog,
            CatalogFixtures.all - adaptor.shortName,
        )

        assertTrue(parts.isEmpty())
    }

    @Test
    fun `only allow-listed containers become parts`() {
        val locker = StorageContainer("locker", "Locker", null, 36, 3)
        val storage = TestStorage.catalog.copy(
            containers = TestStorage.catalog.containers + (locker.shortName to locker),
        )

        val parts = IndustrialParts.containerComponents(storage, catalog)

        assertEquals(
            listOf("box.wooden", "box.wooden.large", "furnace", "furnace.large"),
            parts.map { it.shortName },
        )
    }
}
