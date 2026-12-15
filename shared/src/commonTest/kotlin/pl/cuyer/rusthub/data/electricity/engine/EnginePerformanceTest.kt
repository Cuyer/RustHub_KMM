package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.hundredElementsPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Doc §8.11. */
class EnginePerformanceTest {

    @Test
    fun `forecast of a hundred elements over one day is fast`() {
        val plan = hundredElementsPlan()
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
