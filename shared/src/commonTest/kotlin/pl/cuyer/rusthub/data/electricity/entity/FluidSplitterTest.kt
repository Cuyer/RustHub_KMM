package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.fluidCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.fluidSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.37: the fluid splitter and combiner build as the plain `IOEntity`. */
class FluidSplitterTest {

    /** Barrel "b" at 1 % into fluid splitter "sp", whose first [taps] outputs feed taps t1… */
    private fun splitTo(taps: Int): Simulation = simOf(
        PlanBuilder().apply {
            add(waterBarrel, "b", level(1))
            add(fluidSplitter, "sp")
            wire("b", "Water Out", "sp", "Water In")
            repeat(taps) { i ->
                add(TestTap.component, "t${i + 1}")
                wire("sp", "Water Out ${i + 1}", "t${i + 1}", "Water In")
            }
        }.build(),
        factory = ::testFactory,
    )

    @Test
    fun `a fluid splitter divides the water signal between its connected outputs`() {
        val two = splitTo(2).also { it.advanceSeconds(1.5) }
        val three = splitTo(3).also { it.advanceSeconds(1.5) }

        assertEquals(listOf(5, 5), listOf("t1", "t2").map { two.inputOf(it) })
        assertEquals(listOf(3, 3, 3), listOf("t1", "t2", "t3").map { three.inputOf(it) })
    }

    @Test
    fun `a container drains through a fluid splitter`() {
        val sim = splitTo(1)

        sim.advanceSeconds(6.5)

        assertEquals(170, sim.stored("b"))
    }

    @Test
    fun `a fluid combiner passes water from any input`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(waterBarrel, "b", level(1))
                add(fluidCombiner, "cb")
                add(TestTap.component, "t")
                wire("b", "Water Out", "cb", "Water In 2")
                wire("cb", "Water Out", "t", "Water In")
            }.build(),
            factory = ::testFactory,
        )

        assertEquals(11, sim.inputAfter(1.5, "t"))
    }
}
