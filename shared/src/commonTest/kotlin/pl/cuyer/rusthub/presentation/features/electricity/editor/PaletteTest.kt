package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts

class PaletteTest {

    /** Export items the shared fixtures leave out, with their ports as the catalog lists them. */
    private val outsideFixtures = listOf(
        item("hopper", 8, port("Power In"), port("Industrial In", IoKind.INDUSTRIAL)),
        item("storageadaptor", 1, port("Industrial In", IoKind.INDUSTRIAL), port("Power In")),
        item("abovegroundpool", null),
        item("command.block", null, port("Power In"), port("Passthrough", out = true)),
        item("test.kinetic", 1, port("Power In"), port("Spin", IoKind.KINETIC, out = true)),
    )

    private val palette = buildPalette(CatalogFixtures.all.values + outsideFixtures)

    private fun entry(shortName: String): PaletteEntry =
        palette.firstOrNull { it.shortName == shortName } ?: error("$shortName is not listed")

    private fun assertCategory(category: PaletteCategory, vararg shortNames: String) =
        shortNames.forEach { assertEquals(category, entry(it).category, it) }

    @Test
    fun `palette never assigns a part to circuits`() {
        assertEquals(PaletteCategory.CIRCUITS, PaletteCategory.entries.first())
        assertTrue(palette.none { it.category == PaletteCategory.CIRCUITS })
    }

    @Test
    fun `sources, batteries and routing are Power`() {
        assertCategory(
            PaletteCategory.POWER,
            "electric.solarpanel.large", "generator.wind.scrap",
            "electric.fuelgenerator.small", "generator.water",
            "electric.battery.rechargable.small", "electric.battery.rechargable.large",
            "electrical.branch", "electric.splitter", "electrical.combiner", "electric.blocker",
        )
    }

    @Test
    fun `unobtainable items are Test, ahead of every other rule`() {
        assertCategory(PaletteCategory.TEST, "electric.generator.small", "electric.cabletunnel")
    }

    @Test
    fun `gates, memory, timers, RF, switches, buttons and sensors are Logic`() {
        assertCategory(
            PaletteCategory.LOGIC,
            "electric.andswitch", "electric.orswitch", "electric.xorswitch",
            "electrical.memorycell", "electric.counter", "electric.timer",
            "electric.random.switch", "electric.rf.broadcaster", "electric.rf.receiver",
            "electric.switch", "smart.switch", "electric.button", "electric.pressurepad",
            "electric.hbhfsensor", "electric.laserdetector", "electric.seismicsensor",
            "storage.monitor", "electric.digitalclock", "target.reactive",
        )
    }

    @Test
    fun `anything with a water port is Water, the pump included`() {
        assertCategory(
            PaletteCategory.WATER,
            "waterpump", "water.barrel", "electric.sprinkler", "fluid.splitter", "fluid.switch",
            "powered.water.purifier", "water.purifier", "water.catcher.small",
        )
    }

    @Test
    fun `everything else that takes power is a Consumer`() {
        assertCategory(
            PaletteCategory.CONSUMERS,
            "ceilinglight", "autoturret", "generator.biofuel", "electric.teslacoil",
        )
    }

    @Test
    fun `unmodelled industrial items, the adaptor, portless items and the command block hide`() {
        val listed = palette.map { it.shortName }.toSet()

        listOf(
            "hopper", "storageadaptor", "abovegroundpool", "command.block", "test.kinetic",
        ).forEach { assertTrue(it !in listed, it) }
    }

    @Test
    fun `the industrial tab holds the conveyor, splitter, combiner and the containers`() {
        val withContainers = buildPalette(
            IndustrialParts.withContainers(
                CatalogFixtures.all.values + outsideFixtures,
                TestStorage.catalog,
            ),
        )

        assertEquals(
            setOf(
                "industrial.conveyor", "industrial.splitter", "industrial.combiner",
                "box.wooden", "box.wooden.large", "furnace", "furnace.large", "electric.furnace",
            ),
            withContainers.filter { it.category == PaletteCategory.INDUSTRIAL }
                .map { it.shortName }.toSet(),
        )
        assertTrue(withContainers.none { it.shortName == IndustrialParts.ADAPTOR })
        // A furnace's 3 rW shows; boxes move items unpowered.
        val electric = withContainers.single { it.shortName == "electric.furnace" }
        assertTrue(electric.needsPower)
        assertEquals(3, electric.powerDraw)
        assertEquals(
            listOf(PaletteCategory.WATER, PaletteCategory.INDUSTRIAL, PaletteCategory.TEST),
            PaletteCategory.entries.takeLast(3),
        )
    }

    @Test
    fun `without the storage lists the electric furnace stays a plain power part`() {
        val io = CatalogFixtures.all.values
            .filterNot { it.shortName in IndustrialParts.containers } +
            CatalogFixtures.electricFurnace

        val furnace = buildPalette(io).single { it.shortName == "electric.furnace" }

        assertEquals(PaletteCategory.CONSUMERS, furnace.category)
        assertEquals(3, furnace.powerDraw)
    }

    @Test
    fun `needs power means an electric input and a consumption above zero`() {
        assertTrue(entry("ceilinglight").needsPower)
        assertTrue(entry("waterpump").needsPower)
        assertTrue(entry("powered.water.purifier").needsPower)
        assertTrue(!entry("electric.sprinkler").needsPower)
        assertTrue(!entry("electric.splitter").needsPower)
        assertTrue(!entry("electric.button").needsPower)
    }

    @Test
    fun `power draw is the consumption of a part that needs power`() {
        assertEquals(2, entry("ceilinglight").powerDraw)
        assertEquals(5, entry("waterpump").powerDraw)
        assertEquals(25, entry("electric.teslacoil").powerDraw)
        assertEquals(1, entry("electric.cabletunnel").powerDraw)
    }

    @Test
    fun `power draw is null for parts that need no power`() {
        listOf(
            "electric.button", "electric.splitter", "electric.sprinkler",
            "electric.generator.small",
        ).forEach { assertEquals(null, entry(it).powerDraw, it) }
    }

    @Test
    fun `search finds Test items from any tab`() {
        val found = palette.search("generator").map { it.shortName }

        assertTrue("electric.generator.small" in found)
        assertTrue("electric.fuelgenerator.small" in found)
    }

    @Test
    fun `entries come by category, then by name`() {
        val order = compareBy<PaletteEntry> { it.category }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }

        assertEquals(palette.sortedWith(order), palette)
        // Every part tab holds parts; Circuits holds circuits, never a part.
        assertEquals(
            PaletteCategory.entries - PaletteCategory.CIRCUITS,
            palette.map { it.category }.distinct(),
        )
    }

    @Test
    fun `search matches the name, ignoring case and surrounding spaces`() {
        val solar = palette.search("  sOLAR ").map { it.shortName }

        assertEquals(listOf("electric.solarpanel.large"), solar)
        assertEquals(palette, palette.search("   "))
        assertEquals(emptyList(), palette.search("zzz"))
    }

    private fun port(name: String, kind: IoKind = IoKind.ELECTRIC, out: Boolean = false) =
        IoPort(name, if (out) PortDirection.OUTPUT else PortDirection.INPUT, kind)

    private fun item(shortName: String, consumption: Int?, vararg ports: IoPort) =
        ElectricityComponent(
            shortName = shortName,
            name = shortName,
            iconUrl = null,
            kinds = ports.map { it.kind }.toSet(),
            consumption = consumption,
            generation = null,
            ports = ports.toList(),
        )
}
