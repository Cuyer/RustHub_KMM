package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import pl.cuyer.rusthub.data.electricity.step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.1. */
class SolarPanelTest {

    private fun outputAfterTenSeconds(startHour: Double): Int {
        val sim = simOf(sourceToConsumer(electricSolarpanelLarge, startHour = startHour))
        sim.advanceSeconds(10.0)
        return sim.snapshot().wires.getValue("w1").amount
    }

    @Test
    fun `a solar panel gives full output at noon`() {
        assertEquals(20, outputAfterTenSeconds(12.0))
    }

    @Test
    fun `a solar panel gives nothing at sunrise`() {
        assertEquals(0, outputAfterTenSeconds(6.0))
    }

    @Test
    fun `a solar panel gives part of its output in the late afternoon`() {
        assertEquals(5, outputAfterTenSeconds(17.0))
    }

    @Test
    fun `a solar panel gives nothing at sunset`() {
        assertEquals(0, outputAfterTenSeconds(18.0))
    }

    @Test
    fun `a solar panel gives nothing at night`() {
        assertEquals(0, outputAfterTenSeconds(0.0))
    }

    @Test
    fun `a solar panel changes only on its update tick`() {
        val sim = simOf(sourceToConsumer(electricSolarpanelLarge))

        sim.step(539)
        assertEquals(0, sim.snapshot().elements.getValue("c").input)
        sim.stepFrame()

        assertEquals(20, sim.snapshot().elements.getValue("c").input)
    }

    @Test
    fun `a solar panel is a root entity`() {
        val panel = simOf(sourceToConsumer(electricSolarpanelLarge)).entity("s")!!

        assertTrue(panel.isRootEntity())
        assertEquals(0, panel.consumptionAmount())
    }
}
