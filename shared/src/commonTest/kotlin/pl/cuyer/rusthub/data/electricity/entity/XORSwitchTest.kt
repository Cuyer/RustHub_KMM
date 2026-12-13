package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricXorswitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.XORSwitch
import pl.cuyer.rusthub.data.electricity.simOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.13. */
class XORSwitchTest {

    /** A Test Generator into [into]; the XOR's output through a branch back into [loop]. */
    private fun feedback(into: String, loop: String): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricXorswitch, "x")
            add(electricalBranch, "b")
            wire("s", "Power Output 1", "x", into)
            wire("x", "Power Out", "b", "Power In")
            wire("b", "Power Out", "x", loop)
        }.build(),
    )

    @Test
    fun `an xor switch passes an input only when exactly one is powered`() {
        assertEquals(listOf("0 off", "30 on", "70 on", "0 off"), gateTable(electricXorswitch))
    }

    @Test
    fun `an xor switch consumes nothing and logs no power events`() {
        assertPassive(electricXorswitch)
    }

    @Test
    fun `xor feedback loop oscillates and settle returns`() {
        val sim = feedback(into = "Input A", loop = "Input B")
        sim.advanceSeconds(2.0)

        sim.settle()
        var last = sim.snapshot().wires.getValue("w2").amount
        val seen = mutableSetOf(last)
        var changes = 0
        repeat(60) {
            sim.stepFrame()
            val now = sim.snapshot().wires.getValue("w2").amount
            if (now != last) changes++
            seen += now
            last = now
        }

        assertEquals(setOf(0, 100), seen)
        assertEquals(10, changes)
    }

    @Test
    fun `an xor switch cuts a loop back into its main input`() {
        val sim = feedback(into = "Input B", loop = "Input A")

        sim.advanceSeconds(5.0)
        val outputs = (1..60).map {
            sim.stepFrame()
            sim.snapshot().wires.getValue("w2").amount
        }

        assertEquals(setOf(100), outputs.toSet())
        assertTrue((sim.entity("x") as XORSwitch).loopDetected)
    }
}
