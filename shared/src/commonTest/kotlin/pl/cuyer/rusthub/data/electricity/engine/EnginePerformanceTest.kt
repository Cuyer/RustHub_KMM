package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.ceilinglight
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSolarpanelLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Doc §8.11. */
class EnginePerformanceTest {

    /**
     * 100 elements: 10 large solar panels joined by root combiners, two splitters, four large
     * batteries, three of them through a branch, each feeding 15 ceiling lights in a row; the
     * first branch also powers a pump that fills a barrel over 10 sprinklers in a row.
     */
    private fun hundredElements(): ElectricityPlan = PlanBuilder().apply {
        var sources = (0 until 10).map {
            add(electricSolarpanelLarge, "panel$it") to "Electric Output"
        }
        var combiners = 0
        while (sources.size > 1) {
            sources = sources.chunked(2).map { pair ->
                if (pair.size == 1) return@map pair.single()
                val c = add(electricalCombiner, "combiner${combiners++}")
                wire(pair[0].first, pair[0].second, c, "Root Power 1")
                wire(pair[1].first, pair[1].second, c, "Root Power 2")
                c to "Combined Power Out"
            }
        }
        add(electricSplitter, "split0")
        add(electricSplitter, "split1")
        wire(sources.single().first, sources.single().second, "split0", "Power In")
        val batteries = (0 until 4).map {
            val half = ElementSettings(startLevelPercent = 50)
            add(electricBatteryRechargableLarge, "battery$it", half)
        }
        wire("split0", "Power Out 1", "battery0", "Power In")
        wire("split0", "Power Out 2", "battery1", "Power In")
        wire("split0", "Power Out 3", "split1", "Power In")
        wire("split1", "Power Out 1", "battery2", "Power In")
        wire("split1", "Power Out 2", "battery3", "Power In")
        batteries.forEachIndexed { i, battery ->
            var previous = battery to "Power Output"
            if (i < 3) {
                val branch = add(electricalBranch, "branch$i", ElementSettings(branchAmount = 10))
                wire(battery, "Power Output", branch, "Power In")
                previous = branch to "Power Out"
            }
            repeat(15) { j ->
                val light = add(ceilinglight, "light$i.$j")
                wire(previous.first, previous.second, light, "Power In")
                previous = light to "Passthrough"
            }
        }
        add(waterpump, "pump")
        add(waterBarrel, "barrel")
        wire("branch0", "Branch Out", "pump", "Power In")
        wire("pump", "Water Output", "barrel", "Water In")
        var water = "barrel" to "Water Out"
        repeat(10) { j ->
            val sprinkler = add(electricSprinkler, "sprinkler$j")
            wire(water.first, water.second, sprinkler, "Water In")
            water = sprinkler to "Passthrough"
        }
    }.build()

    @Test
    fun `forecast of a hundred elements over one day is fast`() {
        val plan = hundredElements()
        val runner = ForecastRunner(ElectricityRules.Default, CatalogFixtures.all)
        // A fresh JVM keeps compiling through the first runs (about 230, 165, 135 and 110 ms
        // on an M3 Pro), so the engine is timed once the JIT has settled.
        repeat(3) { runner.forecast(plan, emptyList(), 0) }

        val mark = TimeSource.Monotonic.markNow()
        val forecast = runner.forecast(plan, emptyList(), 0)
        val took = mark.elapsedNow()

        println("Forecast of ${plan.elements.size} elements over one day: $took")
        assertEquals(100, plan.elements.size)
        // Four batteries, the pump and the barrel.
        assertEquals(6, forecast.storages.size)
        assertTrue(took < 200.milliseconds, "took $took")
    }
}
