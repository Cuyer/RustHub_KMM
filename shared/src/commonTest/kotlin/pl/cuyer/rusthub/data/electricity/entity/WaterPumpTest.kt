package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_RESTORED
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.FRESH
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.39. */
class WaterPumpTest {

    /** Source "g" into pump "p" of [water], through branch "br" set to [branch] when given. */
    private fun pump(water: WaterSource? = null, branch: Int? = null): Simulation = simulate {
        add(genericSource, "g")
        add(waterpump, "p", ElementSettings(waterSource = water))
        if (branch == null) {
            wire("g", "Power Out A", "p", "Power In")
        } else {
            add(electricalBranch, "br", ElementSettings(branchAmount = branch))
            wire("g", "Power Out A", "br", "Power In")
            wire("br", "Branch Out", "p", "Power In")
        }
    }

    /** Source "g" through switch "sw", on at the start, into pump "p" over [below] as "t". */
    private fun switchedPump(below: ElectricityComponent? = null): Simulation = simulate {
        add(genericSource, "g")
        add(electricSwitch, "sw", ElementSettings(switchedOn = true))
        add(waterpump, "p")
        wire("g", "Power Out A", "sw", "Power In")
        wire("sw", "Power Out", "p", "Power In")
        if (below != null) {
            add(below, "t")
            wire("p", "Water Output", "t", "Water In")
        }
    }

    @Test
    fun `a pump needs its power`() {
        val short = pump(branch = 4)
        val enough = pump(branch = 5)

        short.advanceSeconds(61.0)
        enough.advanceSeconds(21.0)

        assertFalse(short.snapshot().elements.getValue("p").powered)
        assertEquals(0, short.stored("p"))
        assertTrue(enough.snapshot().elements.getValue("p").powered)
        assertEquals(170, enough.stored("p"))
    }

    @Test
    fun `a pump makes its water source's water every interval`() {
        val salt = pump(SALT)
        val unset = pump()
        val sourceWhileEmpty = unset.entity("p")!!.isWaterSource

        salt.advanceSeconds(20.9)
        val before = salt.stored("p")
        salt.advanceSeconds(0.1)
        val first = salt.stored("p")
        val water = salt.container("p").liquid
        salt.advanceSeconds(20.0)
        unset.advanceSeconds(21.0)

        assertTrue(sourceWhileEmpty)
        assertEquals(0, before)
        assertEquals(170, first)
        assertEquals(SALT, water)
        assertEquals(340, salt.stored("p"))
        assertEquals(FRESH, unset.container("p").liquid)
    }

    @Test
    fun `a pump fills to its capacity and reports it`() {
        val sim = pump()

        sim.advanceSeconds(300.0)

        assertEquals(2000, sim.stored("p"))
        assertEquals(100, sim.levelOf("p"))
        assertEquals(listOf(FULL to 241.0), sim.eventsOf("p"))
    }

    @Test
    fun `a pump stops without power and resumes with it`() {
        val sim = switchedPump()

        sim.advanceSeconds(30.0)
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(40.0)
        val unpowered = sim.stored("p")
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(20.1)

        assertEquals(170, unpowered)
        assertEquals(340, sim.stored("p"))
        assertEquals(listOf(POWER_LOST to 30.0, POWER_RESTORED to 70.0), sim.eventsOf("p"))
    }

    @Test
    fun `a pump without power still feeds what is below it`() {
        val sim = switchedPump(below = TestTap.component)

        sim.advanceSeconds(30.0)
        val atCut = sim.stored("p")
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(30.0)

        assertEquals(120, atCut)
        assertEquals(listOf(POWER_LOST to 30.0, EMPTY to 54.0), sim.eventsOf("p"))
    }

    @Test
    fun `a pump fills the container below it`() {
        val sim = switchedPump(below = waterBarrel)

        sim.advanceSeconds(31.0)
        val before = sim.stored("t")
        sim.advanceSeconds(0.2)
        val first = sim.stored("t")
        sim.advanceSeconds(9.8)

        assertEquals(0, before)
        assertEquals(2, first)
        assertEquals(10, sim.stored("t"))
        assertEquals(330, sim.stored("p"))
    }

    private fun simulate(plan: PlanBuilder.() -> Unit): Simulation =
        simOf(PlanBuilder().apply(plan).build(), factory = ::testFactory)

    @Test
    fun `a powered pump makes 8,5 ml a second, an unpowered one none`() {
        val powered = pump()
        val unpowered = simulate { add(waterpump, "p") }

        powered.advanceSeconds(2.0)
        unpowered.advanceSeconds(2.0)

        assertEquals(8.5, powered.waterRate("p"), absoluteTolerance = 1e-9)
        assertEquals(0.0, unpowered.waterRate("p"), absoluteTolerance = 1e-9)
    }
}
