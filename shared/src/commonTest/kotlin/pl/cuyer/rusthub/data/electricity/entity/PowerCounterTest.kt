package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricCounter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.15. */
class PowerCounterTest {

    /** A Test Generator into counter "n" set to [target], levers on its three counter inputs. */
    private fun counter(target: Int? = null): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricCounter, "n", ElementSettings(counterTarget = target))
            add(TestLever.component, "inc")
            add(TestLever.component, "dec")
            add(TestLever.component, "reset")
            add(genericConsumer, "c")
            wire("s", "Power Output 1", "n", "Power In")
            wire("inc", "Power Out", "n", "Increment Counter")
            wire("dec", "Power Out", "n", "Decrement Counter")
            wire("reset", "Power Out", "n", "Reset Counter")
            wire("n", "Passthrough", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    /** The counter's number and what its consumer gets. */
    private fun Simulation.state(): Pair<Int?, Int> {
        val elements = snapshot().elements
        return elements.getValue("n").stored to elements.getValue("c").input
    }

    private fun Simulation.pulses(leverId: String, times: Int) = repeat(times) { pulse(leverId) }

    @Test
    fun `a counter counts each powered pulse`() {
        val sim = counter()

        sim.pulses("inc", 3)

        assertEquals(3 to 0, sim.state())
    }

    @Test
    fun `a counter passes power at and after its target`() {
        val sim = counter(target = 3)

        sim.pulses("inc", 2)
        val below = sim.state()
        sim.pulse("inc")
        val at = sim.state()
        sim.pulse("inc")

        assertEquals(2 to 0, below)
        assertEquals(3 to 100, at)
        assertEquals(4 to 100, sim.state())
    }

    @Test
    fun `a counter counts down to zero and no further`() {
        val sim = counter()

        sim.pulse("inc")
        sim.pulses("dec", 2)

        assertEquals(0 to 0, sim.state())
    }

    @Test
    fun `reset returns a counter to zero`() {
        val sim = counter(target = 2)

        sim.pulses("inc", 2)
        val reached = sim.state()
        sim.pulse("reset")

        assertEquals(2 to 100, reached)
        assertEquals(0 to 0, sim.state())
    }

    @Test
    fun `a counter defaults to a target of ten`() {
        val sim = counter()

        sim.pulses("inc", 9)
        val nine = sim.state()
        sim.pulse("inc")

        assertEquals(9 to 0, nine)
        assertEquals(10 to 100, sim.state())
    }

    @Test
    fun `clamps out of range counter target`() {
        val sim = counter(target = 0)
        val before = sim.state()

        sim.pulse("inc")

        assertEquals(0 to 0, before)
        assertEquals(1 to 100, sim.state())
    }
}
