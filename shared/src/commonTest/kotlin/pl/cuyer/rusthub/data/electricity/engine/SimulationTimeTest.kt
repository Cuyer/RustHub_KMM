package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestPulseSource
import pl.cuyer.rusthub.data.electricity.TestTank
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_RESTORED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RAIN_STARTED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RAIN_STOPPED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SimulationTimeTest {

    private val sourceToConsumer = PlanBuilder().apply {
        add(CatalogFixtures.genericSource, "s")
        add(CatalogFixtures.genericConsumer, "c")
        wire("s", "Power Out A", "c", "Power In")
    }.build()

    private val pulseToConsumer = PlanBuilder().apply {
        add(TestPulseSource.component, "s")
        add(CatalogFixtures.genericConsumer, "c")
        wire("s", "Power Out", "c", "Power In")
    }.build()

    @Test
    fun `a quiet day skips idle frames`() {
        val sim = simOf(sourceToConsumer)

        sim.advanceSeconds(sim.clock.cycleSeconds)

        assertEquals((sim.clock.cycleSeconds * 60).toLong(), sim.frame)
        assertTrue(sim.framesStepped < 100, "stepped ${sim.framesStepped} frames")
        assertEquals(100, sim.snapshot().elements.getValue("c").input)
    }

    @Test
    fun `fractions of a frame carry over`() {
        val sim = simOf(sourceToConsumer)
        val fps = sim.rules.param(RuleKeys.FRAMES_PER_SECOND)

        repeat(1000) { sim.advanceSeconds(1.0 / (fps * 10)) }

        assertEquals(100L, sim.frame)
    }

    @Test
    fun `settle returns on a quiet circuit`() {
        val sim = simOf(sourceToConsumer)
        sim.step(61)
        sim.entity("s")!!.markDirtyForceUpdateOutputs()
        assertEquals(1, sim.queuedCount())

        sim.settle()

        assertEquals(0, sim.queuedCount())
        assertEquals(66L, sim.frame)
    }

    @Test
    fun `power loss and recovery are logged`() {
        val sim = simOf(pulseToConsumer, factory = ::testFactory)

        sim.advanceSeconds(130.0)

        val events = sim.events.filter { it.elementId == "c" }
        assertEquals(listOf(POWER_LOST, POWER_RESTORED), events.map { it.type })
        assertTrue(events[0].gameSeconds in 60.0..60.5, "lost at ${events[0].gameSeconds}")
        assertTrue(events[1].gameSeconds in 120.0..120.5, "restored at ${events[1].gameSeconds}")
    }

    @Test
    fun `samples every ten in-game minutes`() {
        val plan = PlanBuilder().apply { add(TestTank.component, "t") }.build()
        val sim = simOf(plan, factory = ::testFactory)

        sim.advanceSeconds(sim.clock.gameSecondsAfterHours(1.0))

        assertEquals(10, Simulation.SAMPLE_GAME_MINUTES)
        assertEquals(List(7) { it * 37.5 }, sim.samples.map { it.gameSeconds })
        assertEquals(
            listOf(100, 90, 80, 70, 60, 50, 40),
            sim.samples.map { it.levels.getValue("t") },
        )
    }

    @Test
    fun `actions are logged at their frame and rain changes are events`() {
        val sim = simOf(pulseToConsumer, factory = ::testFactory)
        sim.step(10)

        sim.act(PlayerAction.SetRain(true))
        sim.act(PlayerAction.SetRain(true))
        sim.step(5)
        sim.act(PlayerAction.SetRain(false))

        assertEquals(listOf(10L, 10L, 15L), sim.actions.map { it.frame })
        assertEquals(
            listOf(
                SimulationEvent(10 / 60.0, null, RAIN_STARTED),
                SimulationEvent(15 / 60.0, null, RAIN_STOPPED),
            ),
            sim.events,
        )
    }
}
