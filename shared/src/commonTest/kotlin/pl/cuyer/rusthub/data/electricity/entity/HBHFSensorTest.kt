package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricHbhfsensor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.25. */
class HBHFSensorTest {

    /** [power] into HBHF sensor "h" into consumer "c". */
    private fun sensor(power: ElectricityComponent = electricGeneratorSmall): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "p")
            add(electricHbhfsensor, "h")
            add(genericConsumer, "c")
            wire("p", power.outputs.first().name, "h", "Power In")
            wire("h", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `an hbhf sensor passes one rW per detected player`() {
        val sim = sensor()

        sim.act(PlayerAction.Toggle("h"))
        val one = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("h"))
        val none = sim.inputAfter(0.5, "c")

        assertEquals(1, one)
        assertEquals(0, none)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 2.5), sim.eventsOf("h"))
    }

    @Test
    fun `an hbhf sensor counts again within a second of power arriving`() {
        val sim = sensor(power = TestLever.component)

        sim.act(PlayerAction.Toggle("h"))
        sim.advanceSeconds(1.0)
        sim.act(PlayerAction.Toggle("p"))
        val soon = sim.inputAfter(0.5, "c")

        assertEquals(0, soon)
        assertEquals(1, sim.inputAfter(1.0, "c"))
    }

    @Test
    fun `an hbhf sensor counts nobody from a power cut to its next recount`() {
        val sim = sensor(power = TestLever.component)
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(0.5)
        sim.act(PlayerAction.Toggle("h"))
        val detecting = sim.inputAfter(0.5, "c")

        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(0.2)
        sim.act(PlayerAction.Toggle("p"))
        val restored = sim.inputAfter(0.1, "c")

        assertEquals(1, detecting)
        assertEquals(0, restored)
        assertEquals(1, sim.inputAfter(0.4, "c"))
    }
}
