package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.hundredElementsPlan
import pl.cuyer.rusthub.data.electricity.simOf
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
        // A fresh JVM keeps compiling through the first runs (about 230, 165, 135 and 110 ms
        // on an M3 Pro), so the engine is timed once the JIT has settled.
        repeat(3) { ForecastRunner.forecast(simOf(plan)) }

        val start = simOf(plan)
        val mark = TimeSource.Monotonic.markNow()
        val forecast = ForecastRunner.forecast(start)
        val took = mark.elapsedNow()

        println("Forecast of ${plan.elements.size} elements over one day: $took")
        assertEquals(100, plan.elements.size)
        // Four batteries, the pump and the barrel.
        assertEquals(6, forecast.storages.size)
        assertTrue(took < 200.milliseconds, "took $took")
    }

    @Test
    fun `a forecast five cycles into a run finishes under 200 ms`() {
        val live = simOf(hundredElementsPlan())
        live.advanceSeconds(5 * live.clock.cycleSeconds)
        repeat(3) { ForecastRunner.forecast(live) }

        val mark = TimeSource.Monotonic.markNow()
        ForecastRunner.forecast(live)
        val took = mark.elapsedNow()

        println("Forecast five cycles in: $took")
        assertTrue(took < 200.milliseconds, "took $took")
    }
}
