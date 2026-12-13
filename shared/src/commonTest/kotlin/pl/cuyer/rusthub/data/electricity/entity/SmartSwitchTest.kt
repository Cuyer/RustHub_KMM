package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.smartSwitch
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.20. */
class SmartSwitchTest {

    @Test
    fun `a smart switch toggles like a switch`() {
        val sim = switchSim(smartSwitch)

        sim.act(PlayerAction.Toggle("w"))

        assertEquals(100, sim.inputAfter(0.5, "c"))
        assertEquals(listOf(SWITCHED_ON to 2.0), sim.eventsOf("w"))
    }

    @Test
    fun `switch on and switch off inputs set a smart switch`() {
        val sim = switchSim(smartSwitch)

        sim.pulse("on")
        val on = sim.inputOf("c")
        sim.pulse("off")

        assertEquals(100, on)
        assertEquals(0, sim.inputOf("c"))
    }
}
