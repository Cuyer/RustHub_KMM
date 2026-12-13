package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchedulerTest {

    private class Recorder(spec: EntitySpec) : IoEntity(spec) {
        val calls = mutableListOf<Pair<String, Long>>()
        override fun onInvoke(method: String) {
            calls += method to host.frame
        }
    }

    private fun recorder(): Pair<Simulation, Recorder> {
        val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "r") }.build()
        val sim = simOf(plan, factory = { Recorder(it) })
        return sim to sim.entity("r") as Recorder
    }

    @Test
    fun `invoke fires after its delay`() {
        val (sim, r) = recorder()

        sim.invoke(r, "Ping", 0.5)
        sim.step(29)
        assertTrue(r.calls.isEmpty())
        sim.stepFrame()

        assertEquals(listOf("Ping" to 30L), r.calls)
    }

    @Test
    fun `invoke repeating repeats every interval`() {
        val (sim, r) = recorder()

        sim.invokeRepeating(r, "Tick", 0.5, 1.0)
        sim.step(150)

        assertEquals(listOf("Tick" to 30L, "Tick" to 90L, "Tick" to 150L), r.calls)
    }

    @Test
    fun `cancel invoke stops it`() {
        val (sim, r) = recorder()
        sim.invokeRepeating(r, "Tick", 0.5, 1.0)
        sim.step(30)

        sim.cancelInvoke(r, "Tick")
        sim.step(120)

        assertEquals(listOf("Tick" to 30L), r.calls)
        assertFalse(sim.isInvoking(r, "Tick"))
    }

    @Test
    fun `invokes due in the same frame fire in scheduling order`() {
        val (sim, r) = recorder()

        sim.invoke(r, "B", 1.0)
        sim.invoke(r, "A", 1.0)
        sim.invoke(r, "C", 0.5)
        sim.step(60)

        assertEquals(listOf("C" to 30L, "B" to 60L, "A" to 60L), r.calls)
    }

    @Test
    fun `a second invoke of a pending method replaces it`() {
        val (sim, r) = recorder()

        sim.invoke(r, "Ping", 0.5)
        sim.step(18)
        sim.invoke(r, "Ping", 0.5)
        sim.step(60)

        assertEquals(listOf("Ping" to 48L), r.calls)
    }

    @Test
    fun `invoking a repeating method again restarts it`() {
        val (sim, r) = recorder()

        sim.invokeRepeating(r, "Tick", 0.5, 1.0)
        sim.step(45)
        sim.invokeRepeating(r, "Tick", 0.5, 1.0)
        sim.step(105)

        assertEquals(listOf("Tick" to 30L, "Tick" to 75L, "Tick" to 135L), r.calls)
    }
}
