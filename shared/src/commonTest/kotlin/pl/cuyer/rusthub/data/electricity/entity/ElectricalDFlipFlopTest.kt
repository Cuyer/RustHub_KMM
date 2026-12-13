package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalMemorycell
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.ElectricalDFlipFlop
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.14. */
class ElectricalDFlipFlopTest {

    /** Memory cell "m" on [power]; levers on Set, Reset, Toggle; consumers on both outputs. */
    private fun cell(power: ElectricityComponent = electricGeneratorSmall): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "p")
            add(electricalMemorycell, "m")
            add(TestLever.component, "set")
            add(TestLever.component, "reset")
            add(TestLever.component, "toggle")
            add(genericConsumer, "out")
            add(genericConsumer, "inv")
            wire("p", power.outputs.first().name, "m", "Power In")
            wire("set", "Power Out", "m", "Set")
            wire("reset", "Power Out", "m", "Reset")
            wire("toggle", "Power Out", "m", "Toggle")
            wire("m", "Output", "out", "Power In")
            wire("m", "Inverted Output", "inv", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    /** What the consumers on Output and Inverted Output get. */
    private fun Simulation.outputs(): Pair<Int, Int> {
        val elements = snapshot().elements
        return elements.getValue("out").input to elements.getValue("inv").input
    }

    @Test
    fun `a memory cell starts off with power on the inverted output`() {
        assertEquals(0 to 100, cell().outputs())
    }

    @Test
    fun `set turns a memory cell on and it stays on`() {
        val sim = cell()

        sim.pulse("set")

        assertEquals(100 to 0, sim.outputs())
    }

    @Test
    fun `reset turns a memory cell off`() {
        val sim = cell()

        sim.pulse("set")
        sim.pulse("reset")

        assertEquals(0 to 100, sim.outputs())
    }

    @Test
    fun `set wins over reset`() {
        val sim = cell()

        sim.act(PlayerAction.Toggle("reset"))
        sim.act(PlayerAction.Toggle("set"))
        sim.advanceSeconds(1.0)

        assertEquals(100 to 0, sim.outputs())
    }

    @Test
    fun `toggle flips a memory cell each time`() {
        val sim = cell()

        sim.pulse("toggle")
        val first = sim.outputs()
        sim.pulse("toggle")

        assertEquals(100 to 0, first)
        assertEquals(0 to 100, sim.outputs())
    }

    @Test
    fun `a memory cell without power ignores its inputs`() {
        val sim = cell(power = TestLever.component)

        sim.pulse("set")
        val unpowered = sim.outputs()
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(1.0)

        assertEquals(0 to 0, unpowered)
        assertEquals(0 to 10, sim.outputs())
    }

    @Test
    fun `a memory cell with both outputs wired back into it is shorted`() {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "p")
            add(electricalMemorycell, "m")
            add(electricalBranch, "b1")
            add(electricalBranch, "b2")
            wire("p", "Power Output 1", "m", "Power In")
            wire("m", "Output", "b1", "Power In")
            wire("b1", "Power Out", "m", "Reset")
            wire("m", "Inverted Output", "b2", "Power In")
            wire("b2", "Power Out", "m", "Set")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(3.0)

        val wires = sim.snapshot().wires
        assertTrue((sim.entity("m") as ElectricalDFlipFlop).shortCircuit)
        assertEquals(0, wires.getValue("w2").amount)
        assertEquals(0, wires.getValue("w4").amount)
    }
}
