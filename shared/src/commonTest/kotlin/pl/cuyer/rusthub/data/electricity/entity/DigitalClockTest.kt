package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricDigitalclock
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.18. */
class DigitalClockTest {

    @Test
    fun `a digital clock lights only while powered and passes nothing without alarms`() {
        val plan = PlanBuilder().apply {
            add(TestLever.component, "p")
            add(electricDigitalclock, "d")
            add(genericConsumer, "c")
            wire("p", "Power Out", "d", "Power In")
            wire("d", "Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan, factory = ::testFactory)
        val clock = sim.entity("d")!!

        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(120.0)
        val lit = clock.isOn
        val passed = sim.snapshot().elements.getValue("c").input
        sim.act(PlayerAction.Toggle("p"))
        sim.advanceSeconds(1.0)

        assertTrue(lit)
        assertEquals(0, passed)
        assertFalse(clock.isOn)
    }
}
