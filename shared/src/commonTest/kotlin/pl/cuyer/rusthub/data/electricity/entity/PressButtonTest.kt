package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricButton
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.21. */
class PressButtonTest {

    /** Button "b" into consumer "c", fed by a Test Generator when [powered]. */
    private fun button(powered: Boolean = true): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricButton, "b")
            add(genericConsumer, "c")
            if (powered) wire("s", "Power Output 1", "b", "Power In")
            wire("b", "Power Out", "c", "Power In")
        }.build(),
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a powered button passes its input for half a second`() {
        val sim = button()

        sim.act(PlayerAction.Press("b"))
        val burst = sim.inputAfter(0.4, "c")
        val after = sim.inputAfter(0.2, "c")
        sim.advanceSeconds(4.3)
        val down = sim.entity("b")!!.isOn
        sim.advanceSeconds(0.2)

        assertEquals(100, burst)
        assertEquals(0, after)
        assertTrue(down)
        assertFalse(sim.entity("b")!!.isOn)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 7.0), sim.eventsOf("b"))
    }

    @Test
    fun `an unpowered button sends 2 rW`() {
        val sim = button(powered = false)

        sim.act(PlayerAction.Press("b"))

        assertEquals(2, sim.inputAfter(0.4, "c"))
        assertEquals(0, sim.inputAfter(0.2, "c"))
    }

    @Test
    fun `a press while the button is down changes nothing`() {
        val sim = button()

        sim.act(PlayerAction.Press("b"))
        sim.advanceSeconds(2.0)
        sim.act(PlayerAction.Press("b"))
        sim.advanceSeconds(3.1)

        assertFalse(sim.entity("b")!!.isOn)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 7.0), sim.eventsOf("b"))
    }
}
