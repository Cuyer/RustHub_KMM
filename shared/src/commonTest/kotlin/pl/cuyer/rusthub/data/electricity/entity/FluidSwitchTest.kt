package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.fluidSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_OFF
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.38. */
class FluidSwitchTest {

    /** Barrel "b" at 1 % through fluid switch "fs", [on] at the start, into tap "t". */
    private fun barrelThroughSwitch(on: Boolean): Simulation = simOf(
        PlanBuilder().apply {
            add(waterBarrel, "b", level(1))
            add(fluidSwitch, "fs", ElementSettings(switchedOn = on))
            add(TestTap.component, "t")
            wire("b", "Water Out", "fs", "Fluid Input")
            wire("fs", "Fluid Output", "t", "Water In")
        }.build(),
        factory = ::testFactory,
    )

    @Test
    fun `a fluid switch passes water only while on`() {
        val sim = barrelThroughSwitch(on = false)

        val off = sim.inputAfter(2.0, "t")
        sim.act(PlayerAction.Toggle("fs"))

        assertEquals(0, off)
        assertEquals(12, sim.inputAfter(0.5, "t"))
    }

    @Test
    fun `a fluid switch follows its toggle input`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(TestLever.component, "l")
                add(fluidSwitch, "fs")
                wire("l", "Power Out", "fs", "Toggle")
            }.build(),
            factory = ::testFactory,
        )

        sim.advanceSeconds(2.0)
        sim.act(PlayerAction.Toggle("l"))
        sim.advanceSeconds(0.5)
        val opened = sim.entity("fs")!!.isOn
        sim.advanceSeconds(0.5)
        sim.act(PlayerAction.Toggle("l"))
        sim.advanceSeconds(0.5)

        assertTrue(opened)
        assertFalse(sim.entity("fs")!!.isOn)
        assertEquals(listOf(SWITCHED_ON to 2.0, SWITCHED_OFF to 3.0), sim.eventsOf("fs"))
    }

    @Test
    fun `a fluid switch opening starts the drain behind it`() {
        val sim = barrelThroughSwitch(on = false)

        sim.advanceSeconds(2.0)
        sim.act(PlayerAction.Toggle("fs"))
        sim.advanceSeconds(4.5)

        assertEquals(175, sim.stored("b"))
    }

    @Test
    fun `a closed fluid switch stops the drain behind it`() {
        val sim = barrelThroughSwitch(on = true)

        sim.advanceSeconds(3.5)
        sim.act(PlayerAction.Toggle("fs"))
        sim.advanceSeconds(0.1)
        val justClosed = sim.stored("b")
        sim.advanceSeconds(2.9)

        assertEquals(185, justClosed)
        assertEquals(185, sim.stored("b"))
    }
}
