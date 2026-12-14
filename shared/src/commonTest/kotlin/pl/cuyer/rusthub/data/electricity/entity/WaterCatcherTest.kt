package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherSmall
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.36. */
class WaterCatcherTest {

    /** Catcher "c" of [kind] at [percent], with what [below] adds under it; rain if [rain]. */
    private fun catcher(
        kind: ElectricityComponent = waterCatcherSmall,
        percent: Int = 0,
        rain: Boolean = false,
        below: PlanBuilder.() -> Unit = {},
    ): Simulation = simOf(
        PlanBuilder().apply {
            add(kind, "c", level(percent))
            below()
        }.build(),
        factory = ::testFactory,
    ).also { if (rain) it.act(PlayerAction.SetRain(true)) }

    @Test
    fun `a catcher collects its base rate while dry`() {
        val small = catcher()
        val large = catcher(waterCatcherLarge)

        small.advanceSeconds(59.9)
        val beforeFirst = small.stored("c")
        small.advanceSeconds(7.1)
        val first = small.stored("c")
        small.advanceSeconds(66.0)
        large.advanceSeconds(67.0)

        assertEquals(0, beforeFirst)
        assertEquals(3, first)
        assertEquals(6, small.stored("c"))
        assertEquals(8, large.stored("c"))
    }

    @Test
    fun `a catcher collects its rain rate while raining`() {
        val small = catcher(rain = true)
        val large = catcher(waterCatcherLarge, rain = true)

        small.advanceSeconds(67.0)
        large.advanceSeconds(67.0)

        assertEquals(5_003, small.stored("c"))
        assertEquals(15_008, large.stored("c"))
    }

    @Test
    fun `a catcher sends what it collects to the last container below it`() {
        val sim = catcher(rain = true) {
            add(waterBarrel, "b1")
            add(waterBarrel, "b2")
            wire("c", "Water Out", "b1", "Water In")
            wire("b1", "Water Out", "b2", "Water In")
        }

        sim.advanceSeconds(67.0)

        assertEquals(listOf(0, 0, 5_003), listOf("c", "b1", "b2").map { sim.stored(it) })
    }

    @Test
    fun `a catcher keeps its water when the container below holds salt water`() {
        val sim = catcher(rain = true) {
            add(waterBarrel, "b", level(1, SALT))
            wire("c", "Water Out", "b", "Water In")
        }

        sim.advanceSeconds(67.0)

        assertEquals(5_003, sim.stored("c"))
        assertEquals(200, sim.stored("b"))
        assertEquals(SALT, sim.container("b").liquid)
    }

    @Test
    fun `a catcher fills to its capacity and reports it`() {
        val sim = catcher(percent = 99, rain = true)

        sim.advanceSeconds(67.0)
        val events = sim.eventsOf("c")

        assertEquals(10_000, sim.stored("c"))
        assertEquals(listOf(FULL), events.map { it.first })
        assertTrue(events.single().second in 60.0..66.0, "collected at ${events.single().second}")
    }

    @Test
    fun `a catcher feeds its consumers up to its output flow`() {
        val sim = catcher(percent = 1) {
            add(TestTap.big, "t")
            wire("c", "Water Out", "t", "Water In")
        }

        sim.advanceSeconds(6.5)

        assertEquals(64, sim.stored("c"))
    }

    @Test
    fun `an empty catcher is a water source`() {
        val sim = catcher()

        assertTrue(sim.container("c").isWaterSource)
    }

    @Test
    fun `a catcher's water rate follows its collect rule`() {
        val small = catcher()
        val large = catcher(waterCatcherLarge)
        val rain = catcher(rain = true)

        listOf(small, large, rain).forEach { it.advanceSeconds(1.0) }

        assertEquals(3.0 / 60, small.waterRate("c"), absoluteTolerance = 1e-9)
        assertEquals(8.0 / 60, large.waterRate("c"), absoluteTolerance = 1e-9)
        assertEquals(5003.0 / 60, rain.waterRate("c"), absoluteTolerance = 1e-9)
    }
}
