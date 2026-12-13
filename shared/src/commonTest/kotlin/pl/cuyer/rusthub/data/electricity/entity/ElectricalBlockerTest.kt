package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBlocker
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestPulseSource
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.9. */
class ElectricalBlockerTest {

    /** 100 rW through a blocker to a consumer; [block] feeds Block Passthrough. */
    private fun sim(block: ElectricityComponent? = null): Simulation = simOf(
        PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricBlocker, "bl")
            add(genericConsumer, "c")
            wire("s", "Power Output 1", "bl", "Power In")
            wire("bl", "Power Out", "c", "Power In")
            if (block != null) {
                add(block, "k")
                wire("k", block.outputs.first().name, "bl", "Block Passthrough")
            }
        }.build(),
        factory = ::testFactory,
    )

    private fun Simulation.consumer() = snapshot().elements.getValue("c").input

    @Test
    fun `a blocker passes power through`() {
        val sim = sim()

        sim.advanceSeconds(3.0)

        assertEquals(100, sim.consumer())
    }

    @Test
    fun `a powered block input stops the passthrough`() {
        val sim = sim(block = electricGeneratorSmall)

        sim.advanceSeconds(3.0)

        assertEquals(0, sim.consumer())
    }

    @Test
    fun `the passthrough returns when the block input loses power`() {
        val sim = sim(block = TestPulseSource.component)

        sim.advanceSeconds(30.0)
        assertEquals(0, sim.consumer())
        sim.advanceSeconds(60.0)

        assertEquals(100, sim.consumer())
    }
}
