package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.fluidSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.hitchtroughcombo
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.FRESH
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Doc §7.35. */
class LiquidContainerTest {

    /** Barrel "b" at [percent] of [water] over tap "t" of the kind [tap]. */
    private fun barrelOverTap(
        percent: Int = 1,
        tap: ElectricityComponent = TestTap.component,
        water: WaterSource? = null,
    ): Simulation = simulate {
        PlanBuilder().apply {
            add(waterBarrel, "b", level(percent, water))
            add(tap, "t")
            wire("b", "Water Out", "t", "Water In")
        }
    }

    /** Barrel "b" at [percent] of [water] over a fluid splitter feeding [count] empty troughs. */
    private fun barrelOverTroughs(count: Int, percent: Int = 50): Simulation = simulate {
        PlanBuilder().apply {
            add(waterBarrel, "b", level(percent))
            add(fluidSplitter, "sp")
            wire("b", "Water Out", "sp", "Water In")
            repeat(count) { i ->
                add(hitchtroughcombo, "tr${i + 1}")
                wire("sp", "Water Out ${i + 1}", "tr${i + 1}", "Water In")
            }
        }
    }

    private fun barrel(percent: Int, water: WaterSource? = null): Simulation = simulate {
        PlanBuilder().apply { add(waterBarrel, "b", level(percent, water)) }
    }

    @Test
    fun `a container starts at its start level of its water source`() {
        val fresh = barrel(50)
        val salt = barrel(1, SALT)

        assertEquals(10_000, fresh.stored("b"))
        assertEquals(50, fresh.levelOf("b"))
        assertEquals(FRESH, fresh.container("b").liquid)
        assertTrue(fresh.container("b").isWaterSource)
        assertEquals(200, salt.stored("b"))
        assertEquals(SALT, salt.container("b").liquid)
    }

    @Test
    fun `clamps out of range container start level`() {
        val over = barrel(140)
        val under = barrel(-5)

        assertEquals(20_000, over.stored("b"))
        assertEquals(100, over.levelOf("b"))
        assertEquals(0, under.stored("b"))
        assertEquals(0, under.levelOf("b"))
        assertNull(under.container("b").liquid)
        assertFalse(under.container("b").isWaterSource)
    }

    @Test
    fun `a container signals its water up to its output flow`() {
        val sim = simulate {
            PlanBuilder().apply {
                add(waterBarrel, "b", level(1))
                add(fluidSplitter, "sp")
                wire("b", "Water Out", "sp", "Water In")
            }
        }

        assertEquals(12, sim.inputAfter(1.5, "sp"))
    }

    @Test
    fun `a container feeds what its consumers draw each second`() {
        val sim = barrelOverTap()

        sim.advanceSeconds(6.5)

        assertEquals(170, sim.stored("b"))
    }

    @Test
    fun `a container's draw is capped at its output flow`() {
        val sim = barrelOverTap(tap = TestTap.big)

        sim.advanceSeconds(6.5)

        assertEquals(128, sim.stored("b"))
    }

    @Test
    fun `a container empties and reports it`() {
        val sim = barrelOverTap(tap = TestTap.big)

        sim.advanceSeconds(16.5)
        val left = sim.stored("b")
        sim.advanceSeconds(1.0)

        assertEquals(8, left)
        assertEquals(listOf(EMPTY to 17.0), sim.eventsOf("b"))
        assertEquals(0, sim.inputOf("t"))
    }

    @Test
    fun `a container does not drain past the container below it`() {
        val sim = simulate {
            PlanBuilder().apply {
                add(waterBarrel, "b1", level(1))
                add(waterBarrel, "b2", level(1))
                add(TestTap.component, "t")
                wire("b1", "Water Out", "b2", "Water In")
                wire("b2", "Water Out", "t", "Water In")
            }
        }

        sim.advanceSeconds(6.5)

        assertEquals(200, sim.stored("b1"))
        assertEquals(170, sim.stored("b2"))
    }

    @Test
    fun `a container fills from the container above it and reports it`() {
        val sim = simulate {
            PlanBuilder().apply {
                add(waterBarrel, "b", level(50))
                add(hitchtroughcombo, "tr", level(99))
                wire("b", "Water Out", "tr", "Water In")
            }
        }

        sim.advanceSeconds(9.9)
        val held = sim.stored("tr")
        sim.advanceSeconds(0.1)
        val firstPush = sim.stored("tr")
        sim.advanceSeconds(50.0)

        assertEquals(4_950, held)
        assertEquals(4_952, firstPush)
        assertEquals(listOf(FULL to 58.0), sim.eventsOf("tr"))
        assertEquals(9_950, sim.stored("b"))
    }

    @Test
    fun `a container shares each push between the containers below it`() {
        val sim = barrelOverTroughs(2)

        sim.advanceSeconds(10.0)
        val first = listOf(sim.stored("tr1"), sim.stored("tr2"))
        sim.advanceSeconds(2.0)

        assertEquals(listOf(1, 1), first)
        assertEquals(listOf(2, 2), listOf(sim.stored("tr1"), sim.stored("tr2")))
    }

    @Test
    fun `a container with three containers below it pours out its content at once`() {
        val sim = barrelOverTroughs(3, percent = 1)

        sim.advanceSeconds(10.0)

        assertEquals(listOf(200, 0, 0), listOf("tr1", "tr2", "tr3").map { sim.stored(it) })
        assertEquals(listOf(EMPTY to 10.0), sim.eventsOf("b"))
    }

    @Test
    fun `salt water stays salt through a fluid splitter`() {
        val sim = simulate {
            PlanBuilder().apply {
                add(waterBarrel, "b1", level(50, SALT))
                add(fluidSplitter, "sp")
                add(waterBarrel, "b2")
                wire("b1", "Water Out", "sp", "Water In")
                wire("sp", "Water Out 1", "b2", "Water In")
            }
        }

        sim.advanceSeconds(10.0)

        assertEquals(2, sim.stored("b2"))
        assertEquals(SALT, sim.container("b2").liquid)
    }

    @Test
    fun `a container refuses the other liquid`() {
        val sim = simulate {
            PlanBuilder().apply {
                add(waterBarrel, "b1", level(50, SALT))
                add(waterBarrel, "b2", level(1))
                wire("b1", "Water Out", "b2", "Water In")
            }
        }

        sim.advanceSeconds(20.0)

        assertEquals(10_000, sim.stored("b1"))
        assertEquals(SALT, sim.container("b1").liquid)
        assertEquals(200, sim.stored("b2"))
        assertEquals(FRESH, sim.container("b2").liquid)
    }

    @Test
    fun `a container tells its consumers which water they draw`() {
        val sim = barrelOverTap(water = SALT)

        sim.advanceSeconds(1.5)

        assertEquals(SALT, (sim.entity("t") as TestTap).drawing)
    }

    private fun simulate(plan: () -> PlanBuilder): Simulation =
        simOf(plan().build(), factory = ::testFactory)
}
