package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.engine.entity.GenericSource
import pl.cuyer.rusthub.data.electricity.step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §3.8, the queue rows. */
class ProcessQueueTest {

    private class AdjustableSource(spec: EntitySpec) : GenericSource(spec) {
        var amount = 100
        override fun getCurrentEnergy(): Int = amount
    }

    @Test
    fun `a source powers a chain of consumers in one frame`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(CatalogFixtures.genericConsumer, "a")
            add(CatalogFixtures.genericConsumer, "b")
            add(CatalogFixtures.genericConsumer, "c")
            wire("s", "Power Out A", "a", "Power In")
            wire("a", "Power Out", "b", "Power In")
            wire("b", "Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.step(59)
        assertEquals(0, sim.snapshot().elements.getValue("a").input)
        sim.stepFrame()

        val snapshot = sim.snapshot()
        assertEquals(
            listOf(100, 95, 90),
            listOf("a", "b", "c").map { snapshot.elements.getValue(it).input },
        )
        assertTrue(listOf("a", "b", "c").all { snapshot.elements.getValue(it).powered })
        assertEquals(
            listOf(100, 95, 90),
            listOf("w1", "w2", "w3").map { snapshot.wires.getValue(it).amount },
        )
    }

    @Test
    fun `an unconnected output sends nothing`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(CatalogFixtures.genericConsumer, "a")
            wire("s", "Power Out A", "a", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.step(60)

        val a = sim.snapshot().elements.getValue("a")
        assertTrue(a.powered)
        assertEquals(0, a.output)
    }

    @Test
    fun `a change waits until 0,1 s after the last push`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(CatalogFixtures.genericConsumer, "c")
            wire("s", "Power Out A", "c", "Power In")
        }.build()
        val sim = simOf(plan, factory = { spec ->
            if (spec.component == CatalogFixtures.genericSource) {
                AdjustableSource(spec)
            } else {
                IoEntityFactory.create(spec)
            }
        })
        sim.step(62)
        val source = sim.entity("s") as AdjustableSource

        source.amount = 40
        source.markDirty()
        sim.step(3)
        assertEquals(100, sim.snapshot().elements.getValue("c").input)
        sim.stepFrame()

        assertEquals(66L, sim.frame)
        assertEquals(40, sim.snapshot().elements.getValue("c").input)
    }
}
