package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricButton
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricCounter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.industrial.HATCHET
import pl.cuyer.rusthub.data.electricity.industrial.ORE
import pl.cuyer.rusthub.data.electricity.industrial.STONES
import pl.cuyer.rusthub.data.electricity.industrial.SULFUR_ORE
import pl.cuyer.rusthub.data.electricity.industrial.amount
import pl.cuyer.rusthub.data.electricity.industrial.boxToBox
import pl.cuyer.rusthub.data.electricity.industrial.container
import pl.cuyer.rusthub.data.electricity.industrial.untilMove
import pl.cuyer.rusthub.data.electricity.industrial.untilOn
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Doc §11.8: the industrial circuits of the owner's in-game check, with the counts the game
 * should show. A failure here is fixed in the engine or in the rule, never in the count alone.
 */
class ReferenceIndustrialCircuitsTest {

    @Test
    fun `box to box`() {
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000))))
        sim.untilOn()
        sim.untilMove()
        assertEquals(872, sim.amount("a"))
        assertEquals(128, sim.amount("b"))
        repeat(7) { sim.untilMove() }
        assertEquals(emptyList(), sim.container("a").stacks())
        assertEquals(listOf(SlotStack(0, ORE, 1000)), sim.container("b").stacks())
        assertEquals(List(7) { 128 } + 104, sim.moved)
    }

    @Test
    fun `a splitter to two furnaces`() {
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
        // Slot 0 is the fuel slot: ore goes to the first ore slot.
        assertEquals(listOf(SlotStack(1, ORE, 64)), sim.container("f1").stacks())
        assertEquals(listOf(SlotStack(1, ORE, 64)), sim.container("f2").stacks())
        assertEquals(872, sim.amount("a"))
        repeat(3) { sim.untilMove() }
        assertEquals(256, sim.amount("f1"))
        assertEquals(256, sim.amount("f2"))
        assertEquals(488, sim.amount("a"))
    }

    @Test
    fun `max in destination`() {
        val max = filtered(ConveyorFilter(ORE, maxInDestination = 300))
        val rig = MeteredRig(listOf(SlotStack(0, ORE, 1000)), max)
        val sim = rig.sim
        sim.untilOn()
        sim.untilMove()
        // The outputs reach their wires a frame after the run (§11.6).
        sim.step(1)
        assertEquals(1 to 0, rig.outputs())
        repeat(2) { sim.untilMove() }
        assertEquals(listOf(128, 128, 44), sim.moved)
        sim.step(1)
        assertEquals(1 to 0, rig.outputs())
        // The next run moves nothing and turns the outputs over.
        sim.advanceSeconds(8.0)
        assertEquals(0 to 1, rig.outputs())
        sim.advanceSeconds(60.0)
        assertEquals(listOf(128, 128, 44), sim.moved)
        assertEquals(300, sim.amount("b"))
        assertEquals(700, sim.amount("a"))
    }

    @Test
    fun `buffer`() {
        val buffer = filtered(ConveyorFilter(ORE, buffer = 300))
        val short = simOf(boxToBox(listOf(SlotStack(0, ORE, 200)), buffer))
        short.advanceSeconds(60.0)
        assertTrue(short.transfers.isEmpty())

        val enough = simOf(boxToBox(listOf(SlotStack(0, ORE, 400)), buffer))
        enough.advanceSeconds(60.0)
        assertEquals(listOf(128, 128, 44), enough.moved)
        assertEquals(100, enough.amount("a"))
        assertEquals(300, enough.amount("b"))
    }

    @Test
    fun `all mode`() {
        val both = ConveyorSettings(
            ConveyorMode.ALL,
            listOf(ConveyorFilter(ORE), ConveyorFilter(SULFUR_ORE)),
        )
        val oreOnly = simOf(boxToBox(listOf(SlotStack(0, ORE, 1000)), both))
        oreOnly.advanceSeconds(60.0)
        assertTrue(oreOnly.transfers.isEmpty())

        val mixed = listOf(SlotStack(0, ORE, 1000), SlotStack(1, SULFUR_ORE, 1000))
        val sim = simOf(boxToBox(mixed, both))
        sim.untilOn()
        sim.untilMove()
        assertEquals(128, sim.amount("b", ORE))
        assertEquals(128, sim.amount("b", SULFUR_ORE))

        val twoBoxes = PlanBuilder().apply {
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
        val twice = simOf(twoBoxes)
        twice.untilOn()
        twice.untilMove()
        assertEquals(256, twice.amount("b"))
        assertEquals(872, twice.amount("a1"))
        assertEquals(872, twice.amount("a2"))
    }

    @Test
    fun `filter pass and fail`() {
        val ore = filtered(ConveyorFilter(ORE))
        val passing = MeteredRig(listOf(SlotStack(0, ORE, 1000)), ore)
        passing.sim.untilOn()
        passing.sim.untilMove()
        // The outputs reach their wires a frame after the run (§11.6).
        passing.sim.step(1)
        assertEquals(1 to 0, passing.outputs())

        val failing = MeteredRig(listOf(SlotStack(0, STONES, 1000)), ore)
        val on = failing.sim.untilOn()
        failing.sim.step(FIRST_RUN_FRAMES)
        assertEquals(0 to 0, failing.outputs())
        failing.sim.step(1)
        assertEquals(0 to 1, failing.outputs())
        assertEquals(on + FIRST_RUN_FRAMES + 1, failing.sim.frame)
        assertTrue(failing.sim.transfers.isEmpty())
    }

    @Test
    fun `a category filter`() {
        val storage = TestStorage.catalog.copy(
            items = TestStorage.catalog.items +
                (HATCHET to StorageItem(HATCHET, "Hatchet", null, 1, "Tool")),
        )
        val source = listOf(SlotStack(0, ORE, 1000), SlotStack(1, HATCHET, 1))
        val resources = filtered(ConveyorFilter(category = "Resources"))
        val sim = simOf(boxToBox(source, resources), storage = storage)
        sim.untilOn()
        sim.untilMove()
        assertEquals(128, sim.amount("b", ORE))
        sim.advanceSeconds(60.0)
        assertEquals(1, sim.amount("a", HATCHET))
        assertEquals(0, sim.amount("b", HATCHET))
    }

    @Test
    fun `turn on and passthrough`() {
        var passthrough = ""
        val plan = PlanBuilder().apply {
            add(genericSource, "src")
            add(genericSource, "src2")
            add(electricSplitter, "sp")
            add(electricButton, "on")
            add(electricButton, "off")
            add(woodBox, "a1", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(industrialConveyor, "A", ElementSettings(switchedOn = true))
            add(woodBox, "b1")
            add(woodBox, "a2", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(industrialConveyor, "B", ElementSettings(switchedOn = true))
            add(woodBox, "b2")
            wire("src", "Power Out A", "A", "Power In")
            passthrough = wire("A", "Passthrough", "B", "Power In")
            wire("src2", "Power Out A", "sp", "Power In")
            wire("sp", "Power Out 1", "on", "Power In")
            wire("sp", "Power Out 2", "off", "Power In")
            wire("on", "Power Out", "A", "Turn On")
            wire("off", "Power Out", "A", "Turn Off")
            wire("a1", "Industrial Out", "A", "Industrial Input")
            wire("A", "Industrial Output", "b1", "Industrial In")
            wire("a2", "Industrial Out", "B", "Industrial Input")
            wire("B", "Industrial Output", "b2", "Industrial In")
        }.build()
        val sim = simOf(plan)
        fun passthrough() = sim.snapshot().wires.getValue(passthrough).amount
        fun on(id: String) = sim.snapshot().elements.getValue(id).on

        sim.advanceSeconds(10.0)
        assertEquals(99, passthrough())
        sim.act(PlayerAction.Press("on"))
        var b2 = sim.amount("b2")
        sim.advanceSeconds(20.0)
        assertTrue(on("A"))
        assertEquals(99, passthrough())
        assertTrue(sim.amount("b2") > b2)

        sim.act(PlayerAction.Press("off"))
        sim.advanceSeconds(1.0)
        assertFalse(on("A"))
        val b1 = sim.amount("b1")
        b2 = sim.amount("b2")
        sim.advanceSeconds(20.0)
        assertEquals(99, passthrough())
        assertEquals(b1, sim.amount("b1"))
        assertTrue(sim.amount("b2") > b2)

        sim.act(PlayerAction.Press("on"))
        sim.advanceSeconds(20.0)
        assertTrue(on("A"))
        assertEquals(99, passthrough())
        assertTrue(sim.amount("b1") > b1)
    }

    /** [boxToBox] with Counters in display mode on Filter Pass and Filter Fail. */
    private class MeteredRig(source: List<SlotStack>, settings: ConveyorSettings) {
        private var pass = ""
        private var fail = ""
        val sim: Simulation = simOf(
            boxToBox(source, settings) {
                add(electricCounter, "passMeter")
                add(electricCounter, "failMeter")
                pass = wire("cv", "Filter Pass", "passMeter", "Power In")
                fail = wire("cv", "Filter Fail", "failMeter", "Power In")
            },
        )

        /** What Filter Pass and Filter Fail carry. */
        fun outputs(): Pair<Int, Int> {
            val wires = sim.snapshot().wires
            return wires.getValue(pass).amount to wires.getValue(fail).amount
        }
    }

    private fun filtered(vararg filters: ConveyorFilter) =
        ConveyorSettings(filters = filters.toList())

    private val Simulation.moved: List<Int> get() = transfers.map { it.amount }

    private companion object {
        /** The first move comes 5 s after the conveyor turns on, with no spread (§11.4). */
        const val FIRST_RUN_FRAMES = 300
    }
}
