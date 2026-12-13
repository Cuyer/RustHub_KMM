package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.pulse
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_OFF
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A Test Generator into switch "w", levers on Switch On and Switch Off, consumer "c". */
internal fun switchSim(component: ElectricityComponent, on: Boolean = false): Simulation = simOf(
    PlanBuilder().apply {
        add(electricGeneratorSmall, "s")
        add(component, "w", ElementSettings(switchedOn = on))
        add(TestLever.component, "on")
        add(TestLever.component, "off")
        add(genericConsumer, "c")
        wire("s", "Power Output 1", "w", "Power In")
        wire("on", "Power Out", "w", "Switch On")
        wire("off", "Power Out", "w", "Switch Off")
        wire("w", "Power Out", "c", "Power In")
    }.build(),
    factory = ::testFactory,
).also { it.advanceSeconds(2.0) }

/** Doc §7.19. */
class ElectricSwitchTest {

    @Test
    fun `a switch starts off and passes nothing`() {
        val sim = switchSim(electricSwitch)

        assertEquals(0, sim.inputOf("c"))
        assertFalse(sim.entity("w")!!.isOn)
    }

    @Test
    fun `switchedOn sets a switch on at the start`() {
        assertEquals(100, switchSim(electricSwitch, on = true).inputOf("c"))
    }

    @Test
    fun `toggle flips a switch and logs it`() {
        val sim = switchSim(electricSwitch)

        sim.act(PlayerAction.Toggle("w"))
        val on = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("w"))
        val off = sim.inputAfter(0.5, "c")

        assertEquals(100, on)
        assertEquals(0, off)
        assertEquals(listOf(SWITCHED_ON to 2.0, SWITCHED_OFF to 2.5), sim.eventsOf("w"))
    }

    @Test
    fun `switch on and switch off inputs set a switch`() {
        val sim = switchSim(electricSwitch)

        sim.pulse("on")
        val on = sim.inputOf("c")
        sim.pulse("off")

        assertEquals(100, on)
        assertEquals(0, sim.inputOf("c"))
    }
}
