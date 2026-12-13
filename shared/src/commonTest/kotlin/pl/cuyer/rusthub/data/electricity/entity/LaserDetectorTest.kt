package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricLaserdetector
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestLever
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.24. */
class LaserDetectorTest {

    /** [power] into laser detector "l" into consumer "c". */
    private fun laser(power: ElectricityComponent = electricGeneratorSmall): Simulation = simOf(
        PlanBuilder().apply {
            add(power, "p")
            add(electricLaserdetector, "l")
            add(genericConsumer, "c")
            wire("p", power.outputs.first().name, "l", "Power In")
            wire("l", "Power Out", "c", "Power In")
        }.build(),
        factory = ::testFactory,
    ).also { it.advanceSeconds(2.0) }

    @Test
    fun `a laser detector passes its whole input while it sees something`() {
        val sim = laser()

        sim.act(PlayerAction.Toggle("l"))
        val seeing = sim.inputAfter(0.5, "c")
        sim.act(PlayerAction.Toggle("l"))

        assertEquals(100, seeing)
        assertEquals(0, sim.inputAfter(0.5, "c"))
    }

    @Test
    fun `a laser detector starts seeing once power arrives`() {
        val sim = laser(power = TestLever.component)

        sim.act(PlayerAction.Toggle("l"))
        val unpowered = sim.inputAfter(1.0, "c")
        sim.act(PlayerAction.Toggle("p"))

        assertEquals(0, unpowered)
        assertEquals(10, sim.inputAfter(0.5, "c"))
    }
}
