package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.ceilinglight
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricButton
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricCounter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricFuelgeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricHeater
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricTimer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricXorswitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalMemorycell
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.poweredWaterPurifier
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.entity.eventsOf
import pl.cuyer.rusthub.data.electricity.entity.freshIn
import pl.cuyer.rusthub.data.electricity.entity.inputOf
import pl.cuyer.rusthub.data.electricity.entity.level
import pl.cuyer.rusthub.data.electricity.entity.stored
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Doc §8: the circuits of the owner's in-game check, with the readings the game should show.
 * The readings are derived from the cited rules, not from a run; a failure here is fixed in
 * the engine or in the rule, never in the reading alone.
 */
class ReferenceCircuitsTest {

    private fun Simulation.inputs(vararg ids: String): Map<String, Int> =
        ids.associateWith { inputOf(it) }

    private fun Simulation.powered(id: String): Boolean = snapshot().elements.getValue(id).powered

    /** Runs on to [seconds] after the start. */
    private fun Simulation.at(seconds: Double): Simulation = apply {
        advanceSeconds(seconds - gameSeconds)
    }

    private fun Simulation.pressAt(seconds: Double, id: String) {
        at(seconds)
        act(PlayerAction.Press(id))
    }

    /** When [id] logged [type], in game seconds. */
    private fun Simulation.timesOf(id: String, type: SimulationEventType): List<Double> =
        eventsOf(id).filter { it.first == type }.map { it.second }

    /** Over the next game second: every value [read] gave, and how often it changed. */
    private fun <T> Simulation.overOneSecond(read: Simulation.() -> T): Pair<Set<T>, Int> {
        var last = read()
        val seen = mutableSetOf(last)
        var changes = 0
        repeat(60) {
            stepFrame()
            val now = read()
            if (now != last) changes++
            seen += now
            last = now
        }
        return seen to changes
    }

    @Test
    fun `branch and splitter chain`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(electricalBranch, "br", ElementSettings(branchAmount = 30))
                add(electricHeater, "h")
                add(electricSplitter, "s1")
                add(electricSplitter, "s2")
                listOf("l1", "l2", "l3", "l4", "l5").forEach { add(ceilinglight, it) }
                wire("gen", "Power Output 1", "br", "Power In")
                wire("br", "Branch Out", "h", "Power In")
                wire("br", "Power Out", "s1", "Power In")
                wire("s1", "Power Out 1", "s2", "Power In")
                wire("s1", "Power Out 2", "l1", "Power In")
                wire("s1", "Power Out 3", "l2", "Power In")
                wire("s2", "Power Out 1", "l3", "Power In")
                wire("s2", "Power Out 2", "l4", "Power In")
                wire("s2", "Power Out 3", "l5", "Power In")
            }.build(),
        )

        sim.at(2.0)

        val expected = mapOf(
            "h" to 30, "s1" to 70, "s2" to 24, "l1" to 23, "l2" to 23,
            "l3" to 8, "l4" to 8, "l5" to 8,
        )
        assertEquals(expected, sim.inputs(*expected.keys.toTypedArray()))
        listOf("h", "l1", "l2", "l3", "l4", "l5").forEach { assertTrue(sim.powered(it), it) }
    }

    @Test
    fun `root combiner`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen1")
                add(electricGeneratorSmall, "gen2")
                add(electricalCombiner, "c")
                add(electricSplitter, "s")
                listOf("h1", "h2", "h3").forEach { add(electricHeater, it) }
                wire("gen1", "Power Output 1", "c", "Root Power 1")
                wire("gen2", "Power Output 1", "c", "Root Power 2")
                wire("c", "Combined Power Out", "s", "Power In")
                wire("s", "Power Out 1", "h1", "Power In")
                wire("s", "Power Out 2", "h2", "Power In")
                wire("s", "Power Out 3", "h3", "Power In")
            }.build(),
        )

        sim.at(2.0)

        assertEquals(
            mapOf("s" to 200, "h1" to 67, "h2" to 67, "h3" to 66),
            sim.inputs("s", "h1", "h2", "h3"),
        )
    }

    @Test
    fun `root combiner loop`() {
        var loop = ""
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(electricalCombiner, "c")
                add(electricSplitter, "s")
                add(electricHeater, "h")
                wire("gen", "Power Output 1", "c", "Root Power 1")
                wire("c", "Combined Power Out", "s", "Power In")
                loop = wire("s", "Power Out 1", "c", "Root Power 2")
                wire("s", "Power Out 2", "h", "Power In")
            }.build(),
        )

        sim.at(2.0)
        val (combined, changes) = sim.overOneSecond { inputOf("s") }

        assertEquals(setOf(100), combined)
        assertEquals(0, changes)
        assertEquals(50, sim.snapshot().wires.getValue(loop).amount)
        assertEquals(50, sim.inputOf("h"))
    }

    @Test
    fun `battery through a night`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricSolarpanelLarge, "panel")
                add(electricBatteryRechargableSmall, "b")
                add(ceilinglight, "l")
                add(electricHeater, "h")
                wire("panel", "Electric Output", "b", "Power In")
                wire("b", "Power Output", "l", "Power In")
                wire("l", "Passthrough", "h", "Power In")
            }.build(startHour = 15.0),
        )
        fun timeOf(hour: Double, minute: Int = 0) =
            sim.clock.gameSecondsAfterHours(hour + minute / 60.0 - 15.0)

        val panel = listOf(timeOf(15.0, 15), timeOf(16.0, 30), timeOf(17.0), timeOf(17.0, 35))
            .map { sim.at(it).inputOf("b") }
        val atDusk = sim.at(timeOf(18.0)).stored("b")!!
        sim.at(timeOf(30.0))
        val dry = timeOf(23.0, 53)

        assertEquals(listOf(20, 11, 6, 0), panel)
        assertTrue(abs(atDusk - 2_200) <= 120, "b holds $atDusk at 18:00")
        assertEquals(1, sim.timesOf("b", EMPTY).size)
        listOf("l", "h").forEach { id ->
            val off = sim.timesOf(id, POWER_LOST).single()
            // ±3 game minutes; a night hour lasts 75 s.
            assertTrue(abs(off - dry) <= 3.75, "$id off at $off, expected $dry")
        }
    }

    @Test
    fun `memory cell latch`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(electricalMemorycell, "m")
                add(electricButton, "set")
                add(electricButton, "reset")
                add(ceilinglight, "l")
                add(electricHeater, "h")
                wire("gen", "Power Output 1", "m", "Power In")
                wire("set", "Power Out", "m", "Set")
                wire("reset", "Power Out", "m", "Reset")
                wire("m", "Output", "l", "Power In")
                wire("m", "Inverted Output", "h", "Power In")
            }.build(),
        )

        val start = sim.at(4.0).inputs("l", "h")
        sim.pressAt(5.0, "set")
        val set = sim.at(12.0).inputs("l", "h")
        sim.pressAt(15.0, "reset")
        val reset = sim.at(20.0).inputs("l", "h")

        assertEquals(mapOf("l" to 0, "h" to 100), start)
        assertEquals(mapOf("l" to 100, "h" to 0), set)
        assertEquals(mapOf("l" to 0, "h" to 100), reset)
    }

    /**
     * A Test Generator into [into]; `x` → branch `br` → back into [loop]; a light on
     * Branch Out.
     */
    private fun xorLoop(into: String, loop: String): Pair<Simulation, String> {
        var out = ""
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(electricXorswitch, "x")
                add(electricalBranch, "br")
                add(ceilinglight, "l")
                wire("gen", "Power Output 1", "x", into)
                out = wire("x", "Power Out", "br", "Power In")
                wire("br", "Power Out", "x", loop)
                wire("br", "Branch Out", "l", "Power In")
            }.build(),
        )
        return sim to out
    }

    @Test
    fun `xor loop into input B`() {
        val (sim, out) = xorLoop(into = "Input A", loop = "Input B")

        sim.at(2.0)
        val (amounts, changes) = sim.overOneSecond { snapshot().wires.getValue(out).amount }
        val (light, flickers) = sim.overOneSecond { powered("l") }

        assertEquals(setOf(0, 100), amounts)
        assertEquals(10, changes)
        assertEquals(setOf(true, false), light)
        assertEquals(10, flickers)
    }

    @Test
    fun `xor loop into input A`() {
        val (sim, out) = xorLoop(into = "Input B", loop = "Input A")

        sim.at(2.0)
        val (amounts, _) = sim.overOneSecond { snapshot().wires.getValue(out).amount }
        val (light, _) = sim.overOneSecond { powered("l") }

        assertEquals(setOf(100), amounts)
        assertEquals(setOf(true), light)
    }

    @Test
    fun `timer and counter`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(electricTimer, "t")
                add(electricButton, "b1")
                add(ceilinglight, "l1")
                add(electricCounter, "k", ElementSettings(counterTarget = 3))
                add(electricButton, "b2")
                add(ceilinglight, "l2")
                wire("gen", "Power Output 1", "t", "Power In")
                wire("b1", "Power Out", "t", "Toggle On")
                wire("t", "Power Out", "l1", "Power In")
                wire("gen", "Power Output 2", "k", "Power In")
                wire("b2", "Power Out", "k", "Increment Counter")
                wire("k", "Passthrough", "l2", "Power In")
            }.build(),
        )

        sim.pressAt(2.0, "b1")
        val timerOn = sim.at(11.5).inputOf("l1")
        val timerOff = sim.at(12.5).inputOf("l1")
        val counts = listOf(20.0 to 24.0, 22.0 to 24.0, 26.0 to 30.0, 32.0 to 34.0)
            .map { (press, read) ->
                sim.pressAt(press, "b2")
                sim.at(read)
                sim.stored("k") to sim.inputOf("l2")
            }

        assertEquals(50, timerOn)
        assertEquals(0, timerOff)
        assertEquals(listOf(1 to 0, 1 to 0, 2 to 0, 3 to 50), counts)
    }

    @Test
    fun `pump losing power`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricFuelgeneratorSmall, "gen", ElementSettings(switchedOn = true))
                add(electricSwitch, "sw", ElementSettings(switchedOn = true))
                add(waterpump, "pump")
                add(waterBarrel, "b", level(5))
                add(electricSprinkler, "s1")
                add(electricSprinkler, "s2")
                wire("gen", "Power Out", "sw", "Power In")
                wire("sw", "Power Out", "pump", "Power In")
                wire("pump", "Water Output", "b", "Water In")
                wire("b", "Water Out", "s1", "Water In")
                wire("s1", "Passthrough", "s2", "Water In")
            }.build(),
        )
        val sprinklers = listOf("s1", "s2")

        val oneBatch = sim.at(25.0).stored("pump")
        sim.at(30.0)
        sim.act(PlayerAction.Toggle("sw"))
        val afterCut = sim.at(41.0).stored("pump")
        val spraying = sprinklers.map { sim.at(290.0).entity(it)!!.isOn }
        sim.at(300.0)

        assertEquals(170, oneBatch)
        assertEquals(160, afterCut)
        assertTrue(abs(sim.timesOf("pump", EMPTY).single() - 199.0) <= 1.0)
        assertEquals(listOf(true, true), spraying)
        val dry = sim.timesOf("b", EMPTY).single()
        assertTrue(abs(dry - 293.0) <= 1.0, "b empty at $dry")
        sprinklers.forEach { id ->
            assertEquals(listOf(dry), sim.timesOf(id, POWER_LOST))
            assertTrue(!sim.entity(id)!!.isOn, id)
        }
    }

    @Test
    fun `purifier fed salt water`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricGeneratorSmall, "gen")
                add(waterpump, "pump", ElementSettings(waterSource = SALT))
                add(poweredWaterPurifier, "p")
                wire("gen", "Power Output 1", "pump", "Power In")
                wire("gen", "Power Output 2", "p", "Power In")
                wire("pump", "Water Output", "p", "Water In")
            }.build(),
        )

        sim.at(62.0)
        val early = sim.freshIn("p") to sim.stored("p")!!
        val later = sim.at(303.0).freshIn("p")

        assertEquals(15, early.first)
        assertTrue(early.second <= 6, "p holds ${early.second} ml of salt water")
        assertEquals(135, later)
    }
}
