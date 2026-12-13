package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricPressurepad
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.22–§7.23. */
class PressurePadTest {

    /** Pad "p" into consumer "c", fed by a Test Generator when [powered]. */
    private fun pad(powered: Boolean = true): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricPressurepad, "p")
            add(genericConsumer, "c")
            if (powered) wire("s", "Power Output 1", "p", "Power In")
            wire("p", "Power Out", "c", "Power In")
        }.build(),
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a powered pad passes its input while occupied`() {
        val sim = pad()

        sim.act(PlayerAction.Toggle("p"))
        val burst = sim.inputAfter(0.4, "c")
        val held = sim.inputAfter(0.5, "c")
        sim.advanceSeconds(0.1)
        sim.act(PlayerAction.Toggle("p"))
        val left = sim.inputAfter(0.2, "c")

        assertEquals(100, burst)
        assertEquals(100, held)
        assertEquals(0, left)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 3.0), sim.eventsOf("p"))
    }

    @Test
    fun `an unpowered pad sends 2 rW for half a second`() {
        val sim = pad(powered = false)

        sim.act(PlayerAction.Toggle("p"))

        assertEquals(2, sim.inputAfter(0.4, "c"))
        assertEquals(0, sim.inputAfter(0.2, "c"))
    }
}
