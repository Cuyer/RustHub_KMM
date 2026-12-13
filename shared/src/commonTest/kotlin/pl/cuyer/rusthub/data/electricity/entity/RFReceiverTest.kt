package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfBroadcaster
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricRfReceiver
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.27–§7.28. */
class RFReceiverTest {

    /** Adds a Test Generator feeding broadcaster [id] on [frequency]. */
    private fun PlanBuilder.broadcaster(id: String, frequency: Int) {
        add(electricGeneratorSmall, "$id-power")
        add(electricRfBroadcaster, id, ElementSettings(rfFrequency = frequency))
        wire("$id-power", "Power Output 1", id, "Power In")
    }

    /** Adds receiver [id] on [frequency], fed by a Test Generator, into consumer "[id]-c". */
    private fun PlanBuilder.receiver(id: String, frequency: Int) {
        add(electricGeneratorSmall, "$id-power")
        add(electricRfReceiver, id, ElementSettings(rfFrequency = frequency))
        add(genericConsumer, "$id-c")
        wire("$id-power", "Power Output 1", id, "Power In")
        wire(id, "Power Out", "$id-c", "Power In")
    }

    @Test
    fun `a powered broadcaster powers receivers on its frequency and no others`() {
        val sim = simOf(
            PlanBuilder().apply {
                broadcaster("b", 100)
                receiver("r1", 100)
                receiver("r2", 200)
            }.build(),
        )

        sim.advanceSeconds(2.0)

        assertEquals(99, sim.inputOf("r1-c"))
        assertEquals(0, sim.inputOf("r2-c"))
        assertTrue(sim.entity("r1")!!.isOn)
        assertFalse(sim.entity("r2")!!.isOn)
    }

    /** Adds receiver [id] on [frequency], fed by lever "[id]-power", into consumer "[id]-c". */
    private fun PlanBuilder.leverReceiver(id: String, frequency: Int) {
        add(TestLever.component, "$id-power")
        add(electricRfReceiver, id, ElementSettings(rfFrequency = frequency))
        add(genericConsumer, "$id-c")
        wire("$id-power", "Power Out", id, "Power In")
        wire(id, "Power Out", "$id-c", "Power In")
    }

    @Test
    fun `an unpowered receiver turns on when power arrives`() {
        val plan = PlanBuilder().apply {
            broadcaster("b", 100)
            leverReceiver("r1", 100)
            leverReceiver("r2", 200)
        }.build()
        val sim = simOf(plan, factory = ::testFactory)
        sim.advanceSeconds(2.0)
        val unpowered = sim.inputOf("r1-c")

        sim.act(PlayerAction.Toggle("r1-power"))
        sim.act(PlayerAction.Toggle("r2-power"))
        sim.advanceSeconds(0.5)

        assertEquals(0, unpowered)
        assertEquals(9, sim.inputOf("r1-c"))
        assertEquals(0, sim.inputOf("r2-c"))
    }

    @Test
    fun `clamps out of range frequency`() {
        val sim = simOf(
            PlanBuilder().apply {
                broadcaster("low", 0)
                broadcaster("high", 1_000_000)
                receiver("r1", 1)
                receiver("r2", 999_999)
                receiver("r3", 2)
            }.build(),
        )

        sim.advanceSeconds(2.0)

        assertEquals(99, sim.inputOf("r1-c"))
        assertEquals(99, sim.inputOf("r2-c"))
        assertEquals(0, sim.inputOf("r3-c"))
    }
}
