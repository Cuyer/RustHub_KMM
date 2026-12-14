package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.fluidSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterPurifier
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.WaterPurifier
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.FRESH
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.40. */
class WaterPurifierTest {

    @Test
    fun `a purifier turns salt water into fresh water while its fire burns`() {
        val sim = simulate { add(waterPurifier, "p", level(10, SALT)) }

        sim.advanceSeconds(6.0)
        val salt = sim.stored("p")
        val fresh = sim.freshIn("p")
        sim.advanceSeconds(24.0)

        assertTrue(sim.entity("p")!!.needsWater)
        assertEquals(400, salt)
        assertEquals(25, fresh)
        assertEquals(listOf(EMPTY to 30.0), sim.eventsOf("p"))
        assertEquals(125, sim.freshIn("p"))
        assertEquals(FRESH, (sim.entity("p") as WaterPurifier).purifiedWaterStorage.liquid)
    }

    @Test
    fun `a purifier pours its fresh water into the container below it`() {
        val sim = simulate {
            add(waterPurifier, "p", level(10, SALT))
            add(waterBarrel, "b")
            wire("p", "Water Out", "b", "Water In")
        }

        sim.advanceSeconds(11.0)
        val first = sim.stored("b")
        sim.advanceSeconds(10.0)

        assertEquals(2, first)
        assertEquals(12, sim.stored("b"))
        assertEquals(FRESH, sim.container("b").liquid)
        assertEquals(75, sim.freshIn("p"))
        assertEquals(4, sim.snapshot().wires.getValue("w1").amount)
    }

    @Test
    fun `a purifier boils what the container above it pours in`() {
        val sim = simulate {
            add(waterBarrel, "b", level(1, SALT))
            add(waterPurifier, "p")
            wire("b", "Water Out", "p", "Water In")
        }

        sim.advanceSeconds(13.0)
        val first = sim.freshIn("p")
        sim.advanceSeconds(8.0)

        assertEquals(1, first)
        assertEquals(3, sim.freshIn("p"))
    }

    @Test
    fun `a purifier does not pour its fresh water back into itself`() {
        val sim = simulate {
            add(waterPurifier, "p", level(10))
            add(fluidSplitter, "sp")
            wire("p", "Water Out", "sp", "Water In")
            wire("sp", "Water Out 1", "p", "Water In")
        }

        sim.advanceSeconds(60.0)

        assertEquals(listOf(EMPTY to 30.0), sim.eventsOf("p"))
        assertEquals(0, sim.stored("p"))
        assertEquals(125, sim.freshIn("p"))
    }

    private fun simulate(plan: PlanBuilder.() -> Unit): Simulation =
        simOf(PlanBuilder().apply(plan).build())

    @Test
    fun `a processing purifier uses water at its processing rate`() {
        val sim = simulate { add(waterPurifier, "p", level(10, SALT)) }

        sim.advanceSeconds(6.0)
        val processing = sim.waterRate("p")
        sim.advanceSeconds(25.0)

        assertEquals(-1000.0 / 60, processing, absoluteTolerance = 1e-9)
        assertEquals(0.0, sim.waterRate("p"), absoluteTolerance = 1e-9)
    }
}
