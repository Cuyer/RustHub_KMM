package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.poweredWaterPurifier
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.41. */
class PoweredWaterPurifierTest {

    /** Source "g" and purifier "p" at [percent] % salt water, then [power] wires them. */
    private fun purifier(
        percent: Int = 10,
        power: PlanBuilder.() -> Unit = { wire("g", "Power Out A", "p", "Power In") },
    ): Simulation = simulate {
        add(genericSource, "g")
        add(poweredWaterPurifier, "p", level(percent, SALT))
        power()
    }

    @Test
    fun `a powered purifier needs its power`() {
        val sim = purifier {
            add(electricalBranch, "br", ElementSettings(branchAmount = 4))
            wire("g", "Power Out A", "br", "Power In")
            wire("br", "Branch Out", "p", "Power In")
        }

        sim.advanceSeconds(30.0)

        assertFalse(sim.snapshot().elements.getValue("p").powered)
        assertEquals(500, sim.stored("p"))
        assertEquals(0, sim.freshIn("p"))
    }

    @Test
    fun `a powered purifier turns salt water into fresh water every five seconds`() {
        val sim = purifier()

        sim.advanceSeconds(6.0)
        val first = sim.stored("p") to sim.freshIn("p")
        sim.advanceSeconds(5.0)

        assertTrue(sim.entity("p")!!.needsWater)
        assertEquals(167 to 166, first)
        assertEquals(0, sim.stored("p"))
        assertEquals(250, sim.freshIn("p"))
        assertEquals(listOf(EMPTY to 11.0), sim.eventsOf("p"))
    }

    @Test
    fun `a powered purifier stops when its store is full`() {
        val sim = purifier(percent = 100)

        sim.advanceSeconds(61.0)
        val twelve = sim.freshIn("p")
        sim.advanceSeconds(5.0)
        val thirteen = sim.freshIn("p")
        sim.advanceSeconds(54.0)

        assertEquals(1998, twelve)
        assertEquals(2000, thirteen)
        assertEquals(2000, sim.freshIn("p"))
        assertEquals(1000, sim.stored("p"))
    }

    @Test
    fun `a powered purifier stops without power`() {
        val sim = purifier {
            add(electricSwitch, "sw", ElementSettings(switchedOn = true))
            wire("g", "Power Out A", "sw", "Power In")
            wire("sw", "Power Out", "p", "Power In")
        }

        sim.advanceSeconds(7.0)
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(23.0)

        assertEquals(listOf(POWER_LOST to 7.0), sim.eventsOf("p"))
        assertEquals(167, sim.stored("p"))
        assertEquals(166, sim.freshIn("p"))
    }

    @Test
    fun `a powered purifier converts what the container above it pours in`() {
        val sim = simulate {
            add(genericSource, "g")
            add(waterBarrel, "b", level(1, SALT))
            add(poweredWaterPurifier, "p")
            wire("g", "Power Out A", "p", "Power In")
            wire("b", "Water Out", "p", "Water In")
        }

        val fresh = listOf(11.5, 6.0, 6.0).map { sim.advanceSeconds(it); sim.freshIn("p") }

        assertEquals(listOf(1, 4, 7), fresh)
        assertEquals(0, sim.stored("p"))
    }

    private fun simulate(plan: PlanBuilder.() -> Unit): Simulation =
        simOf(PlanBuilder().apply(plan).build())

    @Test
    fun `a processing purifier uses water at its processing rate`() {
        val powered = purifier()
        val unpowered = purifier(power = {})

        powered.advanceSeconds(6.0)
        unpowered.advanceSeconds(6.0)

        assertEquals(-4000.0 / 60, powered.waterRate("p"), absoluteTolerance = 1e-9)
        assertEquals(0.0, unpowered.waterRate("p"), absoluteTolerance = 1e-9)
    }
}
