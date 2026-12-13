package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfBroadcaster
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfReceiver
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.27. */
class RFBroadcasterTest {

    @Test
    fun `a broadcaster that loses power turns its receivers off`() {
        val plan = PlanBuilder().apply {
            add(TestLever.component, "p")
            add(electricRfBroadcaster, "b", ElementSettings(rfFrequency = 7))
            add(electricGeneratorSmall, "s")
            add(electricRfReceiver, "r", ElementSettings(rfFrequency = 7))
            add(genericConsumer, "c")
            wire("p", "Power Out", "b", "Power In")
            wire("s", "Power Output 1", "r", "Power In")
            wire("r", "Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan, factory = ::testFactory)
        sim.advanceSeconds(2.0)

        sim.act(PlayerAction.Toggle("p"))
        val broadcasting = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("p"))

        assertEquals(99, broadcasting)
        assertEquals(0, sim.inputAfter(0.5, "c"))
    }
}
