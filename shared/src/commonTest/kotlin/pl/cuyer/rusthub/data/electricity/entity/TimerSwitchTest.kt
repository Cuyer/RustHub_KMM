package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricTimer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Doc §7.16. */
class TimerSwitchTest {

    /** Timer "t" set to [seconds], [power] on Power In, lever "k" on Toggle On, consumer "c". */
    private fun timer(
        seconds: Int? = null,
        power: ElectricityComponent = electricGeneratorSmall,
    ): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "s")
            add(electricTimer, "t", ElementSettings(timerSeconds = seconds))
            add(TestLever.component, "k")
            add(genericConsumer, "c")
            wire("s", power.outputs.first().name, "t", "Power In")
            wire("k", "Power Out", "t", "Toggle On")
            wire("t", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    /** Advances [seconds] and returns what the consumer gets. */
    private fun Simulation.after(seconds: Double): Int {
        advanceSeconds(seconds)
        return snapshot().elements.getValue("c").input
    }

    @Test
    fun `a timer passes power for its length after a press`() {
        val sim = timer(seconds = 5)

        sim.act(PlayerAction.Press("t"))

        assertEquals(100, sim.after(4.9))
        assertEquals(0, sim.after(0.2))
    }

    @Test
    fun `a timer ignores a trigger while it runs`() {
        val sim = timer(seconds = 5)

        sim.act(PlayerAction.Press("t"))
        sim.advanceSeconds(3.0)
        sim.act(PlayerAction.Press("t"))

        assertEquals(100, sim.after(1.9))
        assertEquals(0, sim.after(0.2))
    }

    @Test
    fun `a timer starts from its toggle input`() {
        val sim = timer(seconds = 5)

        sim.act(PlayerAction.Toggle("k"))

        assertEquals(100, sim.after(4.9))
        assertEquals(0, sim.after(0.2))
    }

    @Test
    fun `a timer runs for ten seconds by default`() {
        val sim = timer()

        sim.act(PlayerAction.Press("t"))

        assertEquals(100, sim.after(9.9))
        assertEquals(0, sim.after(0.2))
    }

    @Test
    fun `a timer of 0 s or less ends in its first tick`() {
        listOf(0, -5).forEach { seconds ->
            val sim = timer(seconds = seconds)

            sim.act(PlayerAction.Press("t"))

            assertEquals(0, sim.after(0.3), "$seconds s")
            assertFalse(sim.entity("t")!!.isOn, "$seconds s")
        }
    }

    @Test
    fun `a timer without power ignores a press`() {
        val sim = timer(seconds = 5, power = TestLever.component)

        sim.act(PlayerAction.Press("t"))
        sim.advanceSeconds(1.0)
        sim.act(PlayerAction.Toggle("s"))

        assertEquals(0, sim.after(1.0))
        assertFalse(sim.entity("t")!!.isOn)
    }
}
