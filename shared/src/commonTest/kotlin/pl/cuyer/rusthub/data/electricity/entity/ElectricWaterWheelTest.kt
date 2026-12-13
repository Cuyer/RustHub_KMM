package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.generatorWater
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.4. */
class ElectricWaterWheelTest {

    @Test
    fun `a water wheel gives its full output from the first frame`() {
        val sim = simOf(sourceToConsumer(generatorWater))

        sim.stepFrame()

        assertEquals(30, sim.snapshot().wires.getValue("w1").amount)
        assertTrue(sim.entity("s")!!.isRootEntity())
    }
}
