package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.42. */
class SprinklerTest {

    /** Barrel "b" at 1 % over [count] sprinklers in a row: "s1", "s2", … */
    private fun barrelOverSprinklers(count: Int = 1): Simulation = simOf(
        PlanBuilder().apply {
            add(waterBarrel, "b", level(1))
            var from = "b" to "Water Out"
            repeat(count) { i ->
                val id = "s${i + 1}"
                add(electricSprinkler, id)
                wire(from.first, from.second, id, "Water In")
                from = id to "Passthrough"
            }
        }.build(),
    )

    @Test
    fun `a sprinkler uses water every second without power`() {
        val sim = barrelOverSprinklers()

        sim.advanceSeconds(6.5)

        val sprinkler = sim.entity("s1")!!
        assertTrue(sprinkler.isOn)
        assertTrue(sprinkler.needsWater)
        assertEquals(188, sim.stored("b"))
    }

    @Test
    fun `a sprinkler stops when its supply stops`() {
        val sim = barrelOverSprinklers()

        sim.advanceSeconds(99.0)
        val running = sim.entity("s1")!!.isOn
        sim.advanceSeconds(2.0)

        assertTrue(running)
        assertFalse(sim.entity("s1")!!.isOn)
        assertEquals(listOf(EMPTY to 100.0), sim.eventsOf("b"))
        assertEquals(listOf(POWER_LOST to 100.0), sim.eventsOf("s1"))
    }

    @Test
    fun `sprinklers in a row pass on the rest of the signal`() {
        val sim = barrelOverSprinklers(count = 2)

        sim.advanceSeconds(6.5)

        assertEquals(10, sim.inputOf("s2"))
        assertTrue(sim.entity("s2")!!.isOn)
        assertEquals(176, sim.stored("b"))
    }

    @Test
    fun `an On sprinkler uses 2 ml a second, an Off one none`() {
        val on = barrelOverSprinklers()
        val dry = simOf(PlanBuilder().apply { add(electricSprinkler, "s1") }.build())

        on.advanceSeconds(6.5)
        dry.advanceSeconds(6.5)

        assertEquals(-2.0, on.waterRate("s1"), absoluteTolerance = 1e-9)
        assertEquals(0.0, dry.waterRate("s1"), absoluteTolerance = 1e-9)
    }
}
