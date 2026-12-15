package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherSmall
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestPulseSource
import pl.cuyer.rusthub.data.electricity.TestTap
import pl.cuyer.rusthub.data.electricity.copyRigCatalog
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.data.electricity.engine.entity.LiquidContainer
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The live run hands its logs over as it goes (doc §4.4), so a long run keeps none. */
class SimulationLogsTest {

    private val pulsing = PlanBuilder().apply {
        add(TestPulseSource.component, "s")
        add(genericConsumer, "c")
        wire("s", "Power Out", "c", "Power In")
    }.build()

    /** A battery charged by a panel and a barrel drained by a tap, refilled by a catcher. */
    private val stores = PlanBuilder().apply {
        add(electricSolarpanelLarge, "panel")
        add(electricBatteryRechargableLarge, "battery", ElementSettings(startLevelPercent = 40))
        add(genericConsumer, "c")
        wire("panel", "Electric Output", "battery", "Power In")
        wire("battery", "Power Output", "c", "Power In")
        add(waterCatcherSmall, "catcher", ElementSettings(startLevelPercent = 30))
        add(waterBarrel, "barrel", ElementSettings(startLevelPercent = 70))
        add(TestTap.component, "tap")
        wire("catcher", "Water Out", "barrel", "Water In")
        wire("barrel", "Water Out", "tap", "Water In")
    }.build(startHour = 15.0)

    @Test
    fun `taking events returns each event once`() {
        val sim = simOf(pulsing, factory = ::testFactory, catalog = copyRigCatalog)
        sim.advanceSeconds(200.0)

        val first = sim.takeEvents()
        val again = sim.takeEvents()
        sim.advanceSeconds(200.0)
        val later = sim.takeEvents()

        assertTrue(first.isNotEmpty())
        assertEquals(emptyList(), again)
        assertTrue(sim.events.isEmpty())
        assertTrue(later.isNotEmpty() && later.all { it.gameSeconds > 200.0 })
    }

    @Test
    fun `taking samples returns each sample once`() {
        val sim = simOf(pulsing, factory = ::testFactory, catalog = copyRigCatalog)
        sim.advanceSeconds(1000.0)

        val first = sim.takeSamples()
        val again = sim.takeSamples()
        sim.advanceSeconds(1000.0)
        val later = sim.takeSamples()

        assertTrue(first.isNotEmpty())
        assertEquals(emptyList(), again)
        assertTrue(sim.samples.isEmpty())
        assertTrue(later.isNotEmpty() && later.all { it.gameSeconds > 1000.0 })
    }

    @Test
    fun `samples carry the battery and water totals`() {
        val sim = simOf(stores, factory = ::testFactory, catalog = copyRigCatalog)
        var checked = 0
        var seen = sim.samples.size
        repeat(sim.clock.cycleSeconds.toInt() * 60) {
            sim.stepFrame()
            if (sim.samples.size == seen) return@repeat
            seen = sim.samples.size
            val sample = sim.samples.last()
            val containers = sim.entities.filterIsInstance<LiquidContainer>()
            val water = floor(
                containers.sumOf { it.amount.toDouble() } /
                    containers.sumOf { it.maxStackSize.toDouble() } * 100,
            ).toInt()
            assertEquals(sim.snapshot().totals.batteryPercent, sample.batteryPercent)
            assertEquals(water, sample.waterPercent)
            checked++
        }
        assertTrue(checked > 100, "checked $checked samples")
    }

    @Test
    fun `samples without batteries or water carry no totals`() {
        val sim = simOf(pulsing, factory = ::testFactory, catalog = copyRigCatalog)
        sim.advanceSeconds(1000.0)

        assertTrue(sim.samples.isNotEmpty())
        sim.samples.forEach {
            assertNull(it.batteryPercent)
            assertNull(it.waterPercent)
        }
    }
}
