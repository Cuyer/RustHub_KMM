package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The plan totals the editor's summary strip shows (doc §10.1). */
class PlanTotalsTest {

    @Test
    fun `totals count root output and the demand of consumers that get power`() {
        val sim = simOf(sourceToConsumer(CatalogFixtures.genericSource))

        sim.advanceSeconds(2.0)

        val totals = sim.snapshot().totals
        assertEquals(100, totals.generatedRw)
        assertEquals(5, totals.usedRw)
    }

    @Test
    fun `power passed on by a splitter is not generated twice`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "src")
            add(CatalogFixtures.electricSplitter, "sp")
            add(CatalogFixtures.genericConsumer, "c")
            wire("src", "Power Out A", "sp", "Power In")
            wire("sp", "Power Out 1", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        assertEquals(100, sim.snapshot().totals.generatedRw)
    }

    @Test
    fun `a powered conveyor and container count in the power used`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "src")
            add(CatalogFixtures.electricSplitter, "sp")
            add(CatalogFixtures.industrialConveyor, "cv")
            add(CatalogFixtures.woodBox, "box")
            wire("src", "Power Out A", "sp", "Power In")
            wire("sp", "Power Out 1", "cv", "Power In")
            wire("sp", "Power Out 2", "box", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        assertEquals(2, sim.snapshot().totals.usedRw)
    }

    @Test
    fun `an unwired consumer uses nothing`() {
        val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        assertEquals(0, sim.snapshot().totals.usedRw)
    }

    @Test
    fun `battery level is the stored share of all batteries, with no trend when idle`() {
        val plan = PlanBuilder().apply {
            add(
                CatalogFixtures.electricBatteryRechargableLarge,
                "b",
                ElementSettings(startLevelPercent = 50),
            )
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        val totals = sim.snapshot().totals
        assertEquals(50, totals.batteryPercent)
        assertEquals(0, totals.batteryTrend)
    }

    @Test
    fun `a plan without batteries has no battery level`() {
        val sim = simOf(sourceToConsumer(CatalogFixtures.genericSource))

        sim.advanceSeconds(2.0)

        assertNull(sim.snapshot().totals.batteryPercent)
    }

    @Test
    fun `a charging battery trends up`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "g")
            add(CatalogFixtures.electricBatteryRechargableLarge, "b")
            wire("g", "Power Out A", "b", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        assertEquals(1, sim.snapshot().totals.batteryTrend)
    }

    @Test
    fun `water totals add the makers and the users separately`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "g")
            add(CatalogFixtures.waterpump, "p", ElementSettings(waterSource = WaterSource.FRESH))
            add(CatalogFixtures.waterBarrel, "b", ElementSettings(startLevelPercent = 50))
            add(CatalogFixtures.electricSprinkler, "s")
            wire("g", "Power Out A", "p", "Power In")
            wire("p", "Water Output", "b", "Water In")
            wire("b", "Water Out", "s", "Water In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(2.0)

        val totals = sim.snapshot().totals
        assertEquals(8.5, totals.waterInPerSecond, absoluteTolerance = 1e-9)
        assertEquals(2.0, totals.waterOutPerSecond, absoluteTolerance = 1e-9)
    }
}
