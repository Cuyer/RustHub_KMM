package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.generatorWindScrap
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import pl.cuyer.rusthub.data.electricity.step
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.2. */
class ElectricWindmillTest {

    private fun outputAt(windPercent: Int?, frames: Int = 120): Int {
        val sim =
            simOf(sourceToConsumer(generatorWindScrap, ElementSettings(windPercent = windPercent)))
        sim.step(frames)
        return sim.snapshot().wires.getValue("w1").amount
    }

    @Test
    fun `a wind turbine follows its wind setting`() {
        assertEquals(60, outputAt(40))
    }

    @Test
    fun `a wind turbine uses the average wind by default`() {
        assertEquals(75, outputAt(null))
    }

    @Test
    fun `a wind turbine clamps out of range wind`() {
        assertEquals(150, outputAt(140))
        assertEquals(0, outputAt(-20))
    }

    @Test
    fun `a wind turbine starts at one second`() {
        assertEquals(0, outputAt(100, frames = 59))
        assertEquals(150, outputAt(100, frames = 60))
    }

    @Test
    fun `a wind turbine is a root entity`() {
        val turbine = simOf(sourceToConsumer(generatorWindScrap)).entity("s")!!

        assertTrue(turbine.isRootEntity())
        assertEquals(0, turbine.consumptionAmount())
    }
}
