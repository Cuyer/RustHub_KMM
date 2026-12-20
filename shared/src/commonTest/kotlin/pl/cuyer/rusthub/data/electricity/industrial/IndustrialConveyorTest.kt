package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricButton
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.largeWoodBox
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.engine.industrial.ItemContainer
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Doc §11.4–§11.6. */
class IndustrialConveyorTest {

    @Test
    fun `a conveyor without power moves nothing`() {
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), powered = false))
        assertEquals(PlayerActionKind.TOGGLE, sim.actionKinds()["cv"])
        sim.advanceSeconds(10.0)
        sim.act(PlayerAction.Toggle("cv"))
        sim.advanceSeconds(30.0)
        assertFalse(sim.conveyor().isOn)
        assertEquals(1000, sim.amount("a"))
        assertEquals(0, sim.amount("b"))
        assertTrue(sim.transfers.isEmpty())
    }

    @Test
    fun `a powered conveyor moves 128 of a stack every 5 s`() {
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000))))
        val on = sim.untilOn()
        sim.step(299)
        assertEquals(0, sim.amount("b"))
        sim.step(1)
        assertEquals(128, sim.amount("b"))
        assertEquals(872, sim.amount("a"))
        val first = ItemTransfer((on + 300) / 60.0, "cv", "a", "b", ORE, 128)
        assertEquals(listOf(first), sim.transfers)
        val runs = mutableListOf(on + 300, sim.untilMove())
        assertEquals(256, sim.amount("b"))
        repeat(4) { runs += sim.untilMove() }
        assertEquals(128 * 6, sim.amount("b"))
        val gaps = runs.zipWithNext { a, b -> b - a }
        assertTrue(gaps.all { it in 150L..450L }, "gaps $gaps")
        assertTrue(gaps.toSet().size > 1, "gaps $gaps")
    }

    @Test
    fun `turn off stops the moves and turn on resumes them`() {
        val plan = boxToBox(listOf(SlotStack(0, ORE, 1000)), startOn = false) {
            add(genericSource, "src2")
            add(electricSplitter, "sp")
            add(electricButton, "on")
            add(electricButton, "off")
            wire("src2", "Power Out A", "sp", "Power In")
            wire("sp", "Power Out 1", "on", "Power In")
            wire("sp", "Power Out 2", "off", "Power In")
            wire("on", "Power Out", "cv", "Turn On")
            wire("off", "Power Out", "cv", "Turn Off")
        }
        val sim = simOf(plan)
        sim.advanceSeconds(30.0)
        assertFalse(sim.conveyor().isOn)
        assertEquals(0, sim.amount("b"))
        sim.act(PlayerAction.Press("on"))
        sim.untilMove()
        assertTrue(sim.conveyor().isOn)
        assertEquals(128, sim.amount("b"))
        sim.act(PlayerAction.Press("off"))
        sim.advanceSeconds(30.0)
        assertFalse(sim.conveyor().isOn)
        assertEquals(128, sim.amount("b"))
        sim.act(PlayerAction.Press("on"))
        sim.untilMove()
        assertEquals(256, sim.amount("b"))
    }

    @Test
    fun `turn on is ignored when it carries what power in carries`() {
        var passthrough = ""
        // The switch starts on: an off one would send its 0 first, which zeroes the energy too.
        val plan = boxToBox(listOf(SlotStack(0, ORE, 1000)), startOn = false) {
            add(genericSource, "src2")
            add(electricSwitch, "t", ElementSettings(switchedOn = true))
            add(genericConsumer, "lamp")
            wire("src2", "Power Out A", "t", "Power In")
            wire("t", "Power Out", "cv", "Turn On")
            passthrough = wire("cv", "Passthrough", "lamp", "Power In")
        }
        val sim = simOf(plan)
        sim.advanceSeconds(15.0)
        assertFalse(sim.conveyor().isOn)
        assertEquals(99, sim.wire(passthrough))
        // Turn On going to 0 sets the energy to 0, although Power In still carries 100.
        sim.act(PlayerAction.Toggle("t"))
        sim.advanceSeconds(1.0)
        assertTrue(sim.conveyor().hasPower)
        assertEquals(0, sim.wire(passthrough))
        sim.act(PlayerAction.Toggle("t"))
        sim.advanceSeconds(1.0)
        assertTrue(sim.conveyor().isOn)
        assertEquals(99, sim.wire(passthrough))
        sim.untilMove()
        assertEquals(128, sim.amount("b"))
    }

    @Test
    fun `a splitter to two furnaces divides each move`() {
        val plan = PlanBuilder().apply {
            add(genericSource, "src")
            add(woodBox, "a", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(industrialConveyor, "cv", ElementSettings(switchedOn = true))
            add(industrialSplitter, "sp")
            add(furnace, "f1")
            add(furnace, "f2")
            wire("src", "Power Out A", "cv", "Power In")
            wire("a", "Industrial Out", "cv", "Industrial Input")
            wire("cv", "Industrial Output", "sp", "Industrial In")
            wire("sp", "Industrial Out 1", "f1", "Industrial In")
            wire("sp", "Industrial Out 2", "f2", "Industrial In")
        }.build()
        val sim = simOf(plan)
        sim.untilOn()
        sim.untilMove()
        assertEquals(listOf(SlotStack(1, ORE, 64)), sim.container("f1").stacks())
        assertEquals(listOf(SlotStack(1, ORE, 64)), sim.container("f2").stacks())
        assertEquals(872, sim.amount("a"))
    }

    @Test
    fun `max in destination stops a flow at the limit`() {
        val max = filtered(ConveyorFilter(item = ORE, maxInDestination = 300))
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), max))
        sim.untilOn()
        repeat(3) { sim.untilMove() }
        assertEquals(listOf(128, 128, 44), sim.moved)
        sim.advanceSeconds(30.0)
        assertEquals(listOf(128, 128, 44), sim.moved)
        assertEquals(300, sim.amount("b"))
        assertEquals(700, sim.amount("a"))
    }

    @Test
    fun `buffer waits for its amount and keep in source leaves that much behind`() {
        val buffer = filtered(ConveyorFilter(item = ORE, buffer = 300))
        val short = simOf(boxToBox(listOf(SlotStack(0, ORE, 200)), buffer))
        short.advanceSeconds(30.0)
        assertTrue(short.transfers.isEmpty())

        val enough = simOf(boxToBox(listOf(SlotStack(0, ORE, 400)), buffer))
        enough.untilOn()
        repeat(3) { enough.untilMove() }
        assertEquals(listOf(128, 128, 44), enough.moved)
        enough.advanceSeconds(30.0)
        assertEquals(listOf(128, 128, 44), enough.moved)
        assertEquals(100, enough.amount("a"))
        assertEquals(300, enough.amount("b"))

        val keep = filtered(ConveyorFilter(item = ORE, keepInSource = 900))
        val kept = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), keep))
        kept.advanceSeconds(60.0)
        assertEquals(listOf(100), kept.moved)
        assertEquals(900, kept.amount("a"))
    }

    @Test
    fun `all mode moves only when every filter passes`() {
        val both = ConveyorSettings(
            ConveyorMode.ALL,
            listOf(ConveyorFilter(item = ORE), ConveyorFilter(item = SULFUR_ORE)),
        )
        val alone = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), both))
        alone.advanceSeconds(30.0)
        assertTrue(alone.transfers.isEmpty())

        val mixed = listOf(SlotStack(0, ORE, 1000), SlotStack(1, SULFUR_ORE, 1000))
        val sim = simOf(boxToBox(mixed, both))
        sim.untilOn()
        sim.untilMove()
        assertEquals(128, sim.amount("b", ORE))
        assertEquals(128, sim.amount("b", SULFUR_ORE))

        // Metal Ore found in two boxes counts as two passing filters: it moves alone.
        val twice = PlanBuilder().apply {
            add(genericSource, "src")
            add(woodBox, "a1", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(woodBox, "a2", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(industrialCombiner, "cb")
            add(industrialConveyor, "cv", ElementSettings(switchedOn = true, conveyor = both))
            add(woodBox, "b")
            wire("src", "Power Out A", "cv", "Power In")
            wire("a1", "Industrial Out", "cb", "Industrial In 1")
            wire("a2", "Industrial Out", "cb", "Industrial In 2")
            wire("cb", "Industrial Out", "cv", "Industrial Input")
            wire("cv", "Industrial Output", "b", "Industrial In")
        }.build()
        val counted = simOf(twice)
        counted.untilOn()
        counted.untilMove()
        assertEquals(256, counted.amount("b"))
    }

    @Test
    fun `except mode moves everything but the filters`() {
        val except = filtered(ConveyorFilter(item = STONES), mode = ConveyorMode.EXCEPT)
        val source = listOf(SlotStack(0, ORE, 1000), SlotStack(1, STONES, 1000))
        val sim = simOf(boxToBox(source, except))
        sim.untilOn()
        repeat(3) { sim.untilMove() }
        assertEquals(384, sim.amount("b", ORE))
        assertEquals(0, sim.amount("b", STONES))
        assertEquals(1000, sim.amount("a", STONES))
    }

    @Test
    fun `a full destination keeps the items in the source`() {
        val stones = (0 until 18).map { SlotStack(it, STONES, 1000) }
        val rig = FilterRig(listOf(SlotStack(0, ORE, 1000)), destinationContents = stones)
        val sim = rig.sim
        sim.advanceSeconds(60.0)
        // The runs see something to move, so Filter Pass is lit, and move nothing.
        assertEquals(1 to 0, rig.outputs())
        assertTrue(sim.transfers.isEmpty())
        assertEquals(1000, sim.amount("a"))
        assertEquals(0, sim.amount("b"))
    }

    @Test
    fun `a furnace refuses stones and they stay in the box`() {
        val rig = FilterRig(listOf(SlotStack(0, STONES, 1000)), destination = furnace)
        val sim = rig.sim
        sim.advanceSeconds(60.0)
        assertEquals(1 to 0, rig.outputs())
        assertTrue(sim.transfers.isEmpty())
        assertEquals(1000, sim.amount("a", STONES))
        assertTrue(sim.container("b").stacks().isEmpty())
    }

    @Test
    fun `filter pass and filter fail follow what the filters see`() {
        val ore = filtered(ConveyorFilter(item = ORE))
        val passing = FilterRig(listOf(SlotStack(0, ORE, 1000)), ore)
        passing.sim.untilMove()
        passing.sim.step(1)
        assertEquals(1 to 0, passing.outputs())

        val failing = FilterRig(listOf(SlotStack(0, STONES, 1000)), ore)
        val on = failing.sim.untilOn()
        failing.sim.step((on + 301 - failing.sim.frame).toInt())
        assertEquals(0 to 1, failing.outputs())

        val max = filtered(ConveyorFilter(item = ORE, maxInDestination = 128))
        val full = FilterRig(listOf(SlotStack(0, ORE, 1000)), max)
        full.sim.untilMove()
        full.sim.step(1)
        assertEquals(1 to 0, full.outputs())
        // The next run comes at most 7.5 s later and moves nothing: Max is reached.
        full.sim.step(451)
        assertEquals(0 to 1, full.outputs())
        assertEquals(listOf(128), full.sim.moved)
    }

    @Test
    fun `the twelve-stack cap never binds as decompiled`() {
        val stacks = (0 until 20).map { SlotStack(it, ORE, 1000) }
        val sim = simOf(boxToBox(stacks, sourceBox = largeWoodBox))
        sim.untilOn()
        sim.untilMove()
        // 18 moves of 128 and two of 104, which fill a destination stack to 1 000.
        assertEquals(listOf(2512), sim.moved)
        assertEquals(2512, sim.amount("b"))
        val left = sim.container("a").stacks()
        assertEquals(20, left.size)
        assertTrue(left.all { it.amount < 1000 }, "left $left")
    }

    @Test
    fun `a filter on an unknown item matches nothing`() {
        val bad = ConveyorSettings(
            filters = listOf(
                ConveyorFilter(item = "nope"),
                ConveyorFilter(item = ORE, category = "Resources"),
            ),
        )
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), bad))
        sim.advanceSeconds(60.0)
        assertTrue(sim.transfers.isEmpty())

        // A filter with neither is dropped, as the RPC drops it: All goes by Metal Ore alone.
        val empty = filtered(ConveyorFilter(item = ORE), ConveyorFilter(), mode = ConveyorMode.ALL)
        val dropped = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), empty))
        dropped.untilOn()
        dropped.untilMove()
        assertEquals(128, dropped.amount("b"))
    }

    @Test
    fun `filter limits are clamped as the game clamps them`() {
        val wood = List(60) { ConveyorFilter(item = WOOD) }
        assertTrue(movesOre(woodFilters(29) + ConveyorFilter(item = ORE)))
        assertFalse(movesOre(woodFilters(30) + ConveyorFilter(item = ORE)))
        assertTrue(movesOre(woodFilters(29) + woodFilters(1) + ConveyorFilter(item = ORE)))
        assertTrue(movesOre(wood.take(59) + ConveyorFilter(item = ORE)))
        assertFalse(movesOre(wood + ConveyorFilter(item = ORE)))
        assertFalse(movesOre(listOf(ConveyorFilter(item = ORE, buffer = -1))))
        assertFalse(movesOre(listOf(ConveyorFilter(item = ORE, keepInSource = -1))))

        val noLimit = filtered(ConveyorFilter(item = ORE, maxInDestination = -5))
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), noLimit))
        sim.untilOn()
        repeat(3) { sim.untilMove() }
        assertEquals(384, sim.amount("b"))
    }

    @Test
    fun `a category filter matches the item's category`() {
        val storage = TestStorage.catalog.copy(
            items = TestStorage.catalog.items +
                (HATCHET to StorageItem(HATCHET, "Hatchet", null, 1, "Tool")),
        )
        val source = listOf(SlotStack(0, ORE, 1000), SlotStack(1, HATCHET, 1))
        val resources = filtered(ConveyorFilter(category = "Resources"))
        val byResources = simOf(boxToBox(source, resources), storage = storage)
        byResources.untilOn()
        byResources.untilMove()
        assertEquals(128, byResources.amount("b", ORE))
        assertEquals(0, byResources.amount("b", HATCHET))

        val tools = filtered(ConveyorFilter(category = "Tool"))
        val byTool = simOf(boxToBox(source, tools), storage = storage)
        byTool.untilOn()
        byTool.untilMove()
        assertEquals(1, byTool.amount("b", HATCHET))
        assertEquals(0, byTool.amount("b", ORE))
    }

    @Test
    fun `moves run on the industrial queue in the game's order`() {
        val rig = FilterRig(listOf(SlotStack(0, ORE, 1000)))
        val on = rig.sim.untilOn()
        rig.sim.step(300)
        assertEquals(on + 300, rig.sim.frame)
        assertEquals(1, rig.sim.transfers.size)
        assertEquals(0 to 0, rig.outputs())
        rig.sim.step(1)
        assertEquals(1 to 0, rig.outputs())
    }

    @Test
    fun `a copy moves on exactly as the live run`() {
        val buffer = filtered(ConveyorFilter(item = ORE, buffer = 300))
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 400)), buffer))
        sim.untilOn()
        sim.untilMove()
        val copy = sim.copy()
        sim.advanceSeconds(60.0)
        copy.advanceSeconds(60.0)
        assertEquals(listOf(128, 44), copy.moved)
        assertEquals(sim.transfers.drop(1), copy.transfers)
        assertEquals(sim.container("a").stacks(), copy.container("a").stacks())
        assertEquals(sim.container("b").stacks(), copy.container("b").stacks())
    }

    /** [boxToBox] with lamps on Filter Pass and Filter Fail. */
    private inner class FilterRig(
        source: List<SlotStack>,
        settings: ConveyorSettings = ConveyorSettings(),
        destination: ElectricityComponent = woodBox,
        destinationContents: List<SlotStack> = emptyList(),
    ) {
        private var pass = ""
        private var fail = ""
        val sim: Simulation = simOf(
            boxToBox(source, settings, destination, destinationContents) {
                add(genericConsumer, "passLamp")
                add(genericConsumer, "failLamp")
                pass = wire("cv", "Filter Pass", "passLamp", "Power In")
                fail = wire("cv", "Filter Fail", "failLamp", "Power In")
            },
        )

        /** What Filter Pass and Filter Fail send. */
        fun outputs(): Pair<Int, Int> = sim.wire(pass) to sim.wire(fail)
    }

    /**
     * Box "a" → conveyor "cv" → box "b". "src" feeds the conveyor 100 rW unless [powered] is
     * false, and the conveyor is set to start on unless [startOn] is false.
     */
    private fun boxToBox(
        source: List<SlotStack>,
        settings: ConveyorSettings = ConveyorSettings(),
        destination: ElectricityComponent = woodBox,
        destinationContents: List<SlotStack> = emptyList(),
        sourceBox: ElectricityComponent = woodBox,
        powered: Boolean = true,
        startOn: Boolean = true,
        more: PlanBuilder.() -> Unit = {},
    ): ElectricityPlan = PlanBuilder().apply {
        add(genericSource, "src")
        add(sourceBox, "a", ElementSettings(contents = source))
        add(industrialConveyor, "cv", ElementSettings(switchedOn = startOn, conveyor = settings))
        add(destination, "b", ElementSettings(contents = destinationContents))
        if (powered) wire("src", "Power Out A", "cv", "Power In")
        wire("a", "Industrial Out", "cv", "Industrial Input")
        wire("cv", "Industrial Output", "b", "Industrial In")
        more()
    }.build()

    /** Whether box "a"'s Metal Ore reaches box "b" within 30 s through [filters]. */
    private fun movesOre(filters: List<ConveyorFilter>): Boolean {
        val settings = ConveyorSettings(filters = filters)
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), settings))
        sim.advanceSeconds(30.0)
        return sim.amount("b") > 0
    }

    private fun filtered(
        vararg filters: ConveyorFilter,
        mode: ConveyorMode = ConveyorMode.ANY,
    ): ConveyorSettings = ConveyorSettings(mode, filters.toList())

    /** [count] different Wood filters. */
    private fun woodFilters(count: Int): List<ConveyorFilter> =
        (1..count).map { ConveyorFilter(item = WOOD, maxInDestination = it) }

    private fun Simulation.conveyor(): IoEntity = assertNotNull(entity("cv"))

    private fun Simulation.container(id: String): ItemContainer =
        (entity(id) as IndustrialStorageAdaptor).container

    private fun Simulation.amount(id: String, item: String = ORE): Int =
        container(id).stacks().filter { it.item == item }.sumOf { it.amount }

    private fun Simulation.wire(id: String): Int = snapshot().wires.getValue(id).amount

    private val Simulation.moved: List<Int> get() = transfers.map { it.amount }

    /** Steps until the conveyor is on; returns that frame. */
    private fun Simulation.untilOn(): Long {
        repeat(LIMIT) {
            stepFrame()
            if (conveyor().isOn) return frame
        }
        fail("the conveyor never turned on")
    }

    /** Steps to the next run that moves something; returns its frame. */
    private fun Simulation.untilMove(): Long {
        val before = transfers.size
        repeat(LIMIT) {
            stepFrame()
            if (transfers.size > before) return frame
        }
        fail("nothing moved")
    }

    private companion object {
        const val ORE = "metal.ore"
        const val SULFUR_ORE = "sulfur.ore"
        const val STONES = "stones"
        const val WOOD = "wood"
        const val HATCHET = "hatchet"
        const val LIMIT = 3_000
    }
}
