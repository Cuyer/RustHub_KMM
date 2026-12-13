package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.telephone
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_RESTORED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.34. */
class TelephoneTest {

    /** [power] into telephone "t" into consumer "c". */
    private fun phone(power: ElectricityComponent = electricGeneratorSmall): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "p")
            add(telephone, "t")
            add(genericConsumer, "c")
            wire("p", power.outputs.first().name, "t", "Power In")
            wire("t", "Call Passthrough", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a call passes power while it lasts`() {
        val sim = phone()
        val idle = sim.inputOf("c")

        sim.act(PlayerAction.Toggle("t"))
        val call = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("t"))

        assertEquals(0, idle)
        assertEquals(99, call)
        assertEquals(0, sim.inputAfter(0.5, "c"))
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 2.5), sim.eventsOf("t"))
    }

    @Test
    fun `losing power ends a call`() {
        val sim = phone(power = TestLever.component)
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(0.5)

        sim.act(PlayerAction.Toggle("t"))
        val call = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(0.5)
        sim.act(PlayerAction.Toggle("p"))

        assertEquals(9, call)
        assertEquals(0, sim.inputAfter(0.5, "c"))
        assertEquals(
            listOf(TRIGGERED to 2.5, RELEASED to 3.0, POWER_LOST to 3.0, POWER_RESTORED to 3.5),
            sim.eventsOf("t"),
        )
    }
}
