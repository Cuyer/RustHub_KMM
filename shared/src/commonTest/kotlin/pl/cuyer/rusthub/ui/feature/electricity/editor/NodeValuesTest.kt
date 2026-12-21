package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireReading
import kotlin.test.Test
import kotlin.test.assertEquals
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.ConveyorReading
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle

class NodeValuesTest {

    private val catalog: Map<String, ElectricityComponent> = CatalogFixtures.all

    private fun reading(
        input: Int = 0,
        output: Int = 0,
        needed: Int = 0,
        levelPercent: Int? = null,
        waterPerSecond: Double = 0.0,
    ) = ElementReading(
        input = input,
        output = output,
        needed = needed,
        powered = input > 0,
        on = true,
        levelPercent = levelPercent,
        stored = null,
        waterPerSecond = waterPerSecond,
    )

    private fun wire(kind: IoKind = IoKind.ELECTRIC) = Wire(
        id = "w",
        fromElementId = "a",
        fromPort = "Power Out",
        toElementId = "b",
        toPort = "Power In",
        kind = kind,
    )

    @Test
    fun `a container reads its slots used of total`() {
        val reading = reading(needed = 1, levelPercent = 11).copy(
            contents = listOf(SlotStack(0, "metal.ore", 1000), SlotStack(3, "wood", 372)),
        )

        val value = nodeValue(CatalogFixtures.woodBox, reading, TestStorage.catalog)

        assertEquals(NodeValue.Slots(used = 2, total = 18), value)
        assertEquals("2/18", value.text("charging", "draining"))
    }

    @Test
    fun `a conveyor reads what it moved, else why it is idle`() {
        val moved = listOf(ItemAmount("metal.ore", 128), ItemAmount("sulfur.ore", 128))
        val running = reading(input = 100, needed = 1)
            .copy(conveyor = ConveyorReading(moved, idle = null))
        val idle = reading(input = 100, needed = 1)
            .copy(conveyor = ConveyorReading(emptyList(), ConveyorIdle.NO_SOURCE))
        val names = { item: String -> TestStorage.catalog.items.getValue(item).name }
        val words = { reason: ConveyorIdle -> reason.name.lowercase().replace('_', ' ') }

        val runningValue = nodeValue(CatalogFixtures.industrialConveyor, running)
        val idleValue = nodeValue(CatalogFixtures.industrialConveyor, idle)

        assertEquals(NodeValue.Conveyor(moved, idle = null), runningValue)
        assertEquals(
            "128 × Metal Ore +1",
            runningValue.text("charging", "draining", itemName = names, idle = words),
        )
        assertEquals("no source", idleValue.text("charging", "draining", names, words))
    }

    @Test
    fun `a source shows what it generates`() {
        val value = nodeValue(catalog.getValue("test.source"), reading(output = 100))

        assertEquals(NodeValue.Generating(100), value)
    }

    @Test
    fun `a consumer shows what it gets of what it needs`() {
        val turret = catalog.getValue("autoturret")

        assertEquals(NodeValue.Demand(8, 10), nodeValue(turret, reading(input = 8, needed = 10)))
        // More than it needs reads as full, never "12 / 10".
        assertEquals(NodeValue.Demand(10, 10), nodeValue(turret, reading(input = 12, needed = 10)))
    }

    @Test
    fun `a battery shows its level and whether it charges`() {
        val battery = catalog.getValue("electric.battery.rechargable.small")

        val charging = nodeValue(battery, reading(input = 40, output = 10, levelPercent = 78))
        val draining = nodeValue(battery, reading(input = 0, output = 10, levelPercent = 40))

        assertEquals(NodeValue.Level(78, 1), charging)
        assertEquals(NodeValue.Level(40, -1), draining)
    }

    @Test
    fun `a water barrel shows its level without a charge trend`() {
        val barrel = catalog.getValue("water.barrel")

        val value = nodeValue(barrel, reading(input = 12, needed = 1, levelPercent = 62))

        assertEquals(NodeValue.Level(62, 0), value)
    }

    @Test
    fun `a water part shows ml per minute`() {
        val pump = catalog.getValue("waterpump")
        val sprinkler = catalog.getValue("electric.sprinkler")

        val pumping = reading(input = 5, needed = 5, levelPercent = 0, waterPerSecond = 8.5)

        assertEquals(NodeValue.Water(510), nodeValue(pump, pumping))
        assertEquals(NodeValue.Water(-120), nodeValue(sprinkler, reading(waterPerSecond = -2.0)))
    }

    @Test
    fun `a pump without power shows the power it lacks`() {
        val pump = catalog.getValue("waterpump")

        val value = nodeValue(pump, reading(input = 0, needed = 5, levelPercent = 0))

        assertEquals(NodeValue.Demand(0, 5), value)
    }

    @Test
    fun `a routing part shows what it passes on`() {
        val branch = catalog.getValue("electrical.branch")

        assertEquals(NodeValue.Passing(20), nodeValue(branch, reading(input = 30, output = 20)))
    }

    @Test
    fun `a part that only passes water on shows it in ml per minute`() {
        val splitter = catalog.getValue("fluid.splitter")
        val fluidSwitch = catalog.getValue("fluid.switch")

        assertEquals(
            NodeValue.PassingWater(720),
            nodeValue(splitter, reading(input = 12, output = 12)),
        )
        assertEquals(
            NodeValue.PassingWater(240),
            nodeValue(fluidSwitch, reading(input = 4, output = 4)),
        )
        assertEquals("720 ml/min", NodeValue.PassingWater(720).text("charging", "draining"))
    }

    @Test
    fun `an electric furnace short of power shows it, one with power shows its slots`() {
        val furnace = CatalogFixtures.electricFurnaceContainer
        val storage = TestStorage.catalog
        val short = reading(input = 0, needed = 3).copy(powered = false, contents = emptyList())
        val fed = reading(input = 3, needed = 3).copy(powered = true, contents = emptyList())

        assertEquals(NodeValue.Demand(got = 0, needed = 3), nodeValue(furnace, short, storage))
        assertEquals(NodeValue.Slots(used = 0, total = 5), nodeValue(furnace, fed, storage))
    }

    @Test
    fun `an industrial splitter or combiner shows no power`() {
        for (shortName in listOf("industrial.splitter", "industrial.combiner")) {
            val part = catalog.getValue(shortName)

            val value = nodeValue(part, reading(input = 0, output = 0))

            assertEquals(NodeValue.ItemsOnly, value, shortName)
            assertEquals("", value.text("charging", "draining"), shortName)
        }
    }

    @Test
    fun `no component or no reading is Unknown`() {
        val turret = catalog.getValue("autoturret")

        assertEquals(NodeValue.Unknown, nodeValue(null, reading(input = 8, needed = 10)))
        assertEquals(NodeValue.Unknown, nodeValue(turret, null))
    }

    @Test
    fun `a wire pill shows its amount, OFF at zero and ERROR with a wire problem`() {
        val problem = PlanProblem(PlanProblemType.INVALID_WIRE, wireId = "w")
        val otherWire = PlanProblem(PlanProblemType.INVALID_WIRE, wireId = "x")

        assertEquals(
            WirePill("20 rW", PillState.NORMAL),
            wirePill(wire(), WireReading(20), listOf(otherWire)),
        )
        assertEquals(WirePill("0 rW", PillState.OFF), wirePill(wire(), WireReading(0), emptyList()))
        assertEquals(WirePill("0 rW", PillState.OFF), wirePill(wire(), null, emptyList()))
        assertEquals(
            WirePill("20 rW", PillState.ERROR),
            wirePill(wire(), WireReading(20), listOf(problem)),
        )
    }

    @Test
    fun `a water pipe pill shows ml per minute`() {
        val pill = wirePill(wire(IoKind.FLUID), WireReading(12), emptyList())

        assertEquals(WirePill("720 ml/min", PillState.NORMAL), pill)
    }

    @Test
    fun `value texts read as the board shows them`() {
        fun text(value: NodeValue) = value.text(charging = "charging", draining = "draining")

        assertEquals("100 rW", text(NodeValue.Generating(100)))
        assertEquals("8 / 10 rW", text(NodeValue.Demand(8, 10)))
        assertEquals("78% · charging", text(NodeValue.Level(78, 1)))
        assertEquals("40% · draining", text(NodeValue.Level(40, -1)))
        assertEquals("62%", text(NodeValue.Level(62, 0)))
        assertEquals("+510 ml/min", text(NodeValue.Water(510)))
        assertEquals("−120 ml/min", text(NodeValue.Water(-120)))
        assertEquals("20 rW", text(NodeValue.Passing(20)))
        assertEquals("", text(NodeValue.Unknown))
    }
}
