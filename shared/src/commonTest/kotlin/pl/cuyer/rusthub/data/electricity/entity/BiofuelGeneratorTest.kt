package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.generatorBiofuel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.33. */
class BiofuelGeneratorTest {

    /** A Test Generator into generator "g", whose Needs Stirring feeds consumer "c". */
    private fun generator(): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(generatorBiofuel, "g")
            add(genericConsumer, "c")
            wire("s", "Power Output 1", "g", "Power In")
            wire("g", "Needs Stirring", "c", "Power In")
        }.build(),
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a biofuel generator flags stirring while powered`() {
        val sim = generator()
        val idle = sim.inputOf("c")

        sim.act(PlayerAction.Toggle("g"))
        val flagged = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("g"))
        val cleared = sim.inputAfter(0.5, "c")

        assertEquals(0, idle)
        assertEquals(1, flagged)
        assertEquals(0, cleared)
        assertEquals(listOf(TRIGGERED to 2.0, RELEASED to 2.5), sim.eventsOf("g"))
    }

    @Test
    fun `a biofuel generator does not cook while it needs stirring`() {
        val sim = generator()
        val cooking = sim.entity("g")!!.desiredPower()

        sim.act(PlayerAction.Toggle("g"))

        assertEquals(5, cooking)
        assertEquals(0, sim.entity("g")!!.desiredPower())
    }
}
