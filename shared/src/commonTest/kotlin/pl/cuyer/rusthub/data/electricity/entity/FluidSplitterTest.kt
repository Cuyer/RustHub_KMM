package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Doc §7.37: the fluid splitter builds as the game's `Splitter` and the fluid combiner as its
 * `ElectricalCombiner`, both on water.
 */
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

        assertEquals(listOf(6, 6), listOf("t1", "t2").map { two.inputOf(it) })
        assertEquals(listOf(4, 4, 4), listOf("t1", "t2", "t3").map { three.inputOf(it) })
    }

    @Test
    fun `a container drains through a fluid splitter`() {
        val sim = splitTo(1)

        sim.advanceSeconds(6.5)

        assertEquals(170, sim.stored("b"))
    }

    @Test
    fun `one barrel through a fluid splitter feeds six sprinklers`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(waterBarrel, "b", level(50))
                add(fluidSplitter, "sp")
                wire("b", "Water Out", "sp", "Water In")
                (1..3).forEach { i ->
                    add(electricSprinkler, "s$i")
                    add(electricSprinkler, "r$i")
                    wire("sp", "Water Out $i", "s$i", "Water In")
                    wire("s$i", "Passthrough", "r$i", "Water In")
                }
            }.build(),
        )
        val sprinklers = (1..3).flatMap { listOf("s$it", "r$it") }

        sim.advanceSeconds(3.0)

        assertEquals(sprinklers, sprinklers.filter { sim.entity(it)!!.isOn })
    }

    /** A barrel at 1 % into each of the fluid combiner's [inputs], and tap "t" behind it. */
    private fun combine(vararg inputs: Int): Simulation = simOf(
        PlanBuilder().apply {
            add(fluidCombiner, "cb")
            add(TestTap.component, "t")
            wire("cb", "Water Out", "t", "Water In")
            inputs.forEach { i ->
                add(waterBarrel, "b$i", level(1))
                wire("b$i", "Water Out", "cb", "Water In $i")
            }
        }.build(),
        factory = ::testFactory,
    )

    @Test
    fun `a fluid combiner passes water from any input`() {
        assertEquals(12, combine(2).inputAfter(1.5, "t"))
    }

    @Test
    fun `a fluid combiner adds up its three inputs`() {
        assertEquals(24, combine(1, 3).inputAfter(1.5, "t"))
        assertEquals(36, combine(1, 2, 3).inputAfter(1.5, "t"))
    }

    @Test
    fun `a fluid combiner fed only on its third input has no power flag`() {
        val third = combine(3).also { it.advanceSeconds(1.5) }
        val second = combine(2).also { it.advanceSeconds(1.5) }

        assertEquals(12, third.inputOf("t"))
        assertFalse(third.entity("cb")!!.hasPower)
        assertTrue(second.entity("cb")!!.hasPower)
    }
}
