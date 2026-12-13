package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestPulseSource
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReplayTest {

    private val plan = PlanBuilder().apply {
        add(TestPulseSource.component, "s")
        add(CatalogFixtures.genericConsumer, "c")
        wire("s", "Power Out", "c", "Power In")
    }.build()

    @Test
    fun `replay after ten days equals live run`() {
        val live = simOf(plan, factory = ::testFactory)
        val day = live.clock.cycleSeconds
        live.advanceSeconds(day)
        live.act(PlayerAction.Toggle("s"))
        live.advanceSeconds(2 * day)
        live.act(PlayerAction.Toggle("s"))
        live.advanceSeconds(7 * day)

        val replayed = simOf(plan, factory = ::testFactory)
        replayed.replay(live.actions, live.frame)

        assertEquals(live.frame, replayed.frame)
        assertEquals(live.actions, replayed.actions)
        assertEquals(live.snapshot(), replayed.snapshot())
        assertEquals(live.events, replayed.events)
        assertEquals(live.samples, replayed.samples)
        assertTrue(live.events.none { it.gameSeconds > day + 1 && it.gameSeconds < 3 * day })
        assertTrue(live.events.any { it.gameSeconds > 3 * day })
    }
}
