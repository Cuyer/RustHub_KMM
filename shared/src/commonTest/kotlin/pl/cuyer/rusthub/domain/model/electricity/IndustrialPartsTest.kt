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
            listOf(
                "box.wooden", "box.wooden.large", "furnace", "furnace.large", "electric.furnace",
            ),
            parts.map { it.shortName },
        )
    }

    @Test
    fun `an electric furnace part draws its own 3 rW, a box the adaptor's 1`() {
        val parts = IndustrialParts.containerComponents(TestStorage.catalog, catalog)
            .associateBy { it.shortName }

        assertEquals(3, parts.getValue("electric.furnace").consumption)
        assertEquals(1, parts.getValue("box.wooden").consumption)
        // The real electric furnace has no Passthrough: only the adaptor's pipes and its power.
        assertEquals(
            listOf("Industrial In", "Power In", "Industrial Out"),
            parts.getValue("electric.furnace").ports.map { it.name },
        )
    }

    @Test
    fun `an electric furnace alone keeps a plan readable by older apps`() {
        val plan = ElectricityPlan(
            id = "p",
            name = "p",
            createdAtMs = 0,
            updatedAtMs = 0,
            elements = listOf(PlacedElement("e1", "electric.furnace", 0f, 0f)),
        )

        assertEquals(ElectricityPlan.BASE_SCHEMA, plan.requiredSchema())
        val furnace = plan.copy(elements = listOf(PlacedElement("e1", "furnace", 0f, 0f)))
        assertEquals(2, furnace.requiredSchema())
    }
}
