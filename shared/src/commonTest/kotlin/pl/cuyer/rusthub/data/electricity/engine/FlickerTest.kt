package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §3.6 and `DesiredPower`. */
class FlickerTest {

    private fun consumer(): Pair<Simulation, IoEntity> {
        val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
        val sim = simOf(plan)
        return sim to sim.entity("c")!!
    }

    @Test
    fun `a consumer desires its consumption only once powered`() {
        val (_, c) = consumer()

        assertEquals(0, c.desiredPower(0))
        c.updateFromInput(5, 0)

        assertEquals(5, c.desiredPower(0))
    }

    @Test
    fun `more than five changes within a second is flicker`() {
        val (sim, c) = consumer()

        repeat(6) { c.updateFromInput(if (it % 2 == 0) 5 else 2, 0) }

        assertTrue(c.isFlickering())
        assertEquals(2, c.currentEnergy)
        assertEquals(5, c.desiredPower(0))
        sim.step(60)
        assertFalse(c.isFlickering())
    }

    @Test
    fun `five changes are not flicker`() {
        val (_, c) = consumer()

        repeat(5) { c.updateFromInput(if (it % 2 == 0) 5 else 2, 0) }

        assertFalse(c.isFlickering())
    }
}
