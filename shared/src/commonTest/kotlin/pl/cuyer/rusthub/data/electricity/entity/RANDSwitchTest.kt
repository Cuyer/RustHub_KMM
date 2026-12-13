package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRandomSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.17. */
class RANDSwitchTest {

    /** A Test Generator into RAND switch "r", levers on Set and Reset, a consumer on the output. */
    private fun rand(): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricRandomSwitch, "r")
            add(TestLever.component, "set")
            add(TestLever.component, "reset")
            add(genericConsumer, "c")
            wire("s", "Power Output 1", "r", "Power In")
            wire("set", "Power Out", "r", "Set")
            wire("reset", "Power Out", "r", "Reset")
            wire("r", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    private fun Simulation.passed(): Int = snapshot().elements.getValue("c").input

    /** What the consumer gets after each of twelve Set pulses. */
    private fun rolls(): List<Int> {
        val sim = rand()
        return (1..12).map {
            sim.pulse("set")
            sim.passed()
        }
    }

    @Test
    fun `a rand switch rolls on each powered set input the same way every run`() {
        val first = rolls()

        assertEquals(first, rolls())
        assertEquals(setOf(0, 100), first.toSet())
    }

    @Test
    fun `reset turns a rand switch off`() {
        val sim = rand()
        repeat(12) { if (sim.passed() == 0) sim.pulse("set") }
        val rolledOn = sim.passed()

        sim.pulse("reset")

        assertEquals(100, rolledOn)
        assertEquals(0, sim.passed())
    }
}
