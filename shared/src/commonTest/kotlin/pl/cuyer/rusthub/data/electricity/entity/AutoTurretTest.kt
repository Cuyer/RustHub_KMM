package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.autoturret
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

/** Doc §7.31. */
class AutoTurretTest {

    /** A Test Generator into turret "t", consumers on its three outputs; not yet run. */
    private fun turret(): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(autoturret, "t")
            add(genericConsumer, "target")
            add(genericConsumer, "low")
            add(genericConsumer, "none")
            wire("s", "Power Output 1", "t", "Power In")
            wire("t", "Has Target", "target", "Power In")
            wire("t", "Low Ammo", "low", "Power In")
            wire("t", "No Ammo", "none", "Power In")
        }.build(),
    )

    @Test
    fun `a turret comes online two seconds after power arrives`() {
        val sim = turret()

        sim.advanceSeconds(2.9)
        val booting = sim.entity("t")!!.isOn
        sim.advanceSeconds(0.3)

        assertFalse(booting)
        assertTrue(sim.entity("t")!!.isOn)
    }

    @Test
    fun `an online turret reports a target`() {
        val sim = turret()
        sim.advanceSeconds(4.0)

        sim.act(PlayerAction.Toggle("t"))
        val seen = sim.inputAfter(0.5, "target")
        sim.advanceSeconds(0.5)
        sim.act(PlayerAction.Toggle("t"))
        val lost = sim.inputAfter(0.5, "target")

        assertEquals(1, seen)
        assertEquals(0, lost)
        assertEquals(0 to 0, sim.inputOf("low") to sim.inputOf("none"))
        assertEquals(listOf(TRIGGERED to 4.0, RELEASED to 5.0), sim.eventsOf("t"))
    }

    @Test
    fun `a target seen while booting counts once the turret is online`() {
        val sim = turret()
        sim.advanceSeconds(2.0)

        sim.act(PlayerAction.Toggle("t"))
        val booting = sim.inputAfter(0.9, "target")

        assertEquals(0, booting)
        assertEquals(1, sim.inputAfter(0.3, "target"))
    }
}
