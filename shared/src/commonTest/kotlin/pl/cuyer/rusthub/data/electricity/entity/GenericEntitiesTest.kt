package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §3.8, the generic source and consumer rows. */
class GenericEntitiesTest {

    private val sourceToConsumer = PlanBuilder().apply {
        add(CatalogFixtures.genericSource, "s")
        add(CatalogFixtures.genericConsumer, "c")
        wire("s", "Power Out A", "c", "Power In")
    }.build()

    @Test
    fun `nothing flows before the first second`() {
        val sim = simOf(sourceToConsumer)

        sim.step(59)

        val c = sim.snapshot().elements.getValue("c")
        assertEquals(0, c.input)
        assertFalse(c.powered)
    }

    @Test
    fun `a source powers a consumer at one second`() {
        val sim = simOf(sourceToConsumer)

        sim.step(60)

        val snapshot = sim.snapshot()
        assertEquals(100, snapshot.elements.getValue("c").input)
        assertTrue(snapshot.elements.getValue("c").powered)
        assertEquals(5, snapshot.elements.getValue("c").needed)
        assertEquals(100, snapshot.wires.getValue("w1").amount)
    }

    @Test
    fun `a consumer below its need stays unpowered`() {
        val heavy = CatalogFixtures.genericConsumer
            .copy(shortName = "test.heavy", consumption = 150)
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(heavy, "h")
            add(CatalogFixtures.genericConsumer, "c")
            wire("s", "Power Out A", "h", "Power In")
            wire("h", "Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan, catalog = CatalogFixtures.all + (heavy.shortName to heavy))

        sim.step(60)

        val snapshot = sim.snapshot()
        assertEquals(100, snapshot.elements.getValue("h").input)
        assertFalse(snapshot.elements.getValue("h").powered)
        assertEquals(0, snapshot.wires.getValue("w2").amount)
        assertEquals(0, snapshot.elements.getValue("c").input)
    }

    @Test
    fun `a source splits between connected outputs`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(CatalogFixtures.genericConsumer, "c1")
            add(CatalogFixtures.genericConsumer, "c2")
            wire("s", "Power Out A", "c1", "Power In")
            wire("s", "Power Out B", "c2", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.step(60)

        val snapshot = sim.snapshot()
        assertEquals(50, snapshot.wires.getValue("w1").amount)
        assertEquals(50, snapshot.wires.getValue("w2").amount)
        assertEquals(100, snapshot.elements.getValue("s").output)
    }
}
