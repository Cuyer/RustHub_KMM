package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.storageMonitor
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Doc §7.30. */
class StorageMonitorTest {

    /** Monitor "m", fed by a Test Generator if [powered], into consumers "out" and "pass". */
    private fun monitor(powered: Boolean = true): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(storageMonitor, "m")
            add(genericConsumer, "out")
            add(genericConsumer, "pass")
            if (powered) wire("s", "Power Output 1", "m", "Power In")
            wire("m", "Power Out", "out", "Power In")
            wire("m", "Passthrough", "pass", "Power In")
        }.build(),
    ).also { it.advanceSeconds(2.0) }

    private fun Simulation.monitorOutputs(): Pair<Int, Int> = inputOf("out") to inputOf("pass")

    @Test
    fun `a storage monitor pulses when its contents change`() {
        val sim = monitor()
        val idle = sim.monitorOutputs()

        sim.act(PlayerAction.Press("m"))
        sim.advanceSeconds(0.4)
        val pulse = sim.monitorOutputs()
        sim.advanceSeconds(0.2)

        assertEquals(0 to 99, idle)
        assertEquals(1 to 98, pulse)
        assertEquals(0 to 99, sim.monitorOutputs())
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 2.5), sim.eventsOf("m"))
    }

    @Test
    fun `a storage monitor resets half a second after the last change`() {
        val sim = monitor()

        sim.act(PlayerAction.Press("m"))
        sim.advanceSeconds(0.3)
        sim.act(PlayerAction.Press("m"))
        sim.advanceSeconds(0.4)
        val stillOn = sim.monitorOutputs()
        sim.advanceSeconds(0.2)

        assertEquals(1 to 98, stillOn)
        assertEquals(0 to 99, sim.monitorOutputs())
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 2.8), sim.eventsOf("m"))
    }

    @Test
    fun `an unpowered storage monitor ignores changes`() {
        val sim = monitor(powered = false)

        sim.act(PlayerAction.Press("m"))
        sim.advanceSeconds(0.4)

        assertFalse(sim.entity("m")!!.isOn)
        assertEquals(emptyList(), sim.eventsOf("m"))
    }
}
