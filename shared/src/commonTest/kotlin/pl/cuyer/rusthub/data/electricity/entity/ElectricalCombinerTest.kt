package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.8. */
class ElectricalCombinerTest {

    private fun input(sim: Simulation, id: String) = sim.snapshot().elements.getValue(id).input

    @Test
    fun `a root combiner sums its root inputs`() {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s1")
            add(electricGeneratorSmall, "s2")
            add(electricalCombiner, "rc")
            add(genericConsumer, "c")
            wire("s1", "Power Output 1", "rc", "Root Power 1")
            wire("s2", "Power Output 1", "rc", "Root Power 2")
            wire("rc", "Combined Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(3.0)

        assertEquals(200, input(sim, "c"))
    }

    @Test
    fun `a root combiner passes nothing from a non-root input`() {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s1")
            add(electricalBranch, "b", ElementSettings(branchAmount = 30))
            add(electricGeneratorSmall, "s2")
            add(electricalCombiner, "rc")
            add(genericConsumer, "c")
            wire("s1", "Power Output 1", "b", "Power In")
            wire("b", "Branch Out", "rc", "Root Power 1")
            wire("s2", "Power Output 1", "rc", "Root Power 2")
            wire("rc", "Combined Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(3.0)

        assertEquals(100, input(sim, "c"))
    }

    @Test
    fun `a root combiner cuts a loop back into itself`() {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricalCombiner, "rc")
            add(electricSplitter, "sp")
            add(genericConsumer, "c")
            wire("s", "Power Output 1", "rc", "Root Power 1")
            wire("rc", "Combined Power Out", "sp", "Power In")
            wire("sp", "Power Out 1", "rc", "Root Power 2")
            wire("sp", "Power Out 2", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(5.0)

        assertEquals(100, sim.snapshot().wires.getValue("w2").amount)
        assertEquals(50, input(sim, "c"))
    }

    /** A Test Generator through [hops] splitters into Root Power 1, another into Root Power 2. */
    private fun chained(hops: Int): Int {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s1")
            add(electricGeneratorSmall, "s2")
            add(electricalCombiner, "rc")
            add(genericConsumer, "c")
            var from = "s1" to "Power Output 1"
            repeat(hops) { n ->
                add(electricSplitter, "sp$n")
                wire(from.first, from.second, "sp$n", "Power In")
                from = "sp$n" to "Power Out 1"
            }
            wire(from.first, from.second, "rc", "Root Power 1")
            wire("s2", "Power Output 1", "rc", "Root Power 2")
            wire("rc", "Combined Power Out", "c", "Power In")
        }.build()
        val sim = simOf(plan)
        sim.advanceSeconds(5.0)
        return input(sim, "c")
    }

    @Test
    fun `a root combiner cuts an input 15 or more steps from its source`() {
        assertEquals(200, chained(hops = 14))
        assertEquals(100, chained(hops = 15))
    }

    @Test
    fun `a root combiner is a root entity`() {
        val plan = PlanBuilder().apply { add(electricalCombiner, "rc") }.build()
        val rc = simOf(plan).entity("rc")!!

        assertTrue(rc.isRootEntity())
        assertEquals(0, rc.consumptionAmount())
    }
}
