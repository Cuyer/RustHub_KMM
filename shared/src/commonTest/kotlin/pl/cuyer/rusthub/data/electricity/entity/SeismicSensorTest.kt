package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSeismicsensor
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

/** Doc §7.26. */
class SeismicSensorTest {

    /** [power] into seismic sensor "q" into consumer "c". */
    private fun sensor(power: ElectricityComponent = electricGeneratorSmall): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "p")
            add(electricSeismicsensor, "q")
            add(genericConsumer, "c")
            wire("p", power.outputs.first().name, "q", "Power In")
            wire("q", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a seismic sensor passes its level while shaken and three seconds after`() {
        val sim = sensor()

        sim.act(PlayerAction.Toggle("q"))
        val shaking = sim.inputAfter(1.0, "c")
        sim.advanceSeconds(1.0)
        sim.act(PlayerAction.Toggle("q"))
        val held = sim.inputAfter(2.9, "c")
        val quiet = sim.inputAfter(0.2, "c")

        assertEquals(1, shaking)
        assertEquals(1, held)
        assertEquals(0, quiet)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 4.0), sim.eventsOf("q"))
    }

    @Test
    fun `a seismic sensor resumes when power returns while it shakes`() {
        val sim = sensor(power = TestLever.component)
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(0.5)

        sim.act(PlayerAction.Toggle("q"))
        val shaking = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("p"))
        val cut = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("p"))

        assertEquals(1, shaking)
        assertEquals(0, cut)
        assertEquals(1, sim.inputAfter(0.5, "c"))
    }
}
