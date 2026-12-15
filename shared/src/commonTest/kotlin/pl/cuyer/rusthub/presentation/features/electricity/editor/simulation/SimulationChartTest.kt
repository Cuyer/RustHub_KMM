package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.data.electricity.engine.GameClock
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.LevelSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The chart's totals over the last and next 12 game hours (plan ruling 11). */
class SimulationChartTest {

    private fun hours(startHour: Double): (Double) -> Double =
        GameClock(ElectricityRules.Default, startHour)::elapsedHours

    private fun sample(seconds: Double, battery: Int? = 50, water: Int? = null) =
        LevelSample(seconds, emptyMap(), batteryPercent = battery, waterPercent = water)

    /** One in-game hour every 100 game seconds, for tests about windows rather than rates. */
    private val linear: (Double) -> Double = { it / 100.0 }

    @Test
    fun `a sample one day hour back sits at minus one`() {
        val chart = simulationChart(
            past = listOf(sample(900.0 - 225.0, battery = 40), sample(900.0, battery = 41)),
            forecast = emptyList(),
            nowSeconds = 900.0,
            elapsedHours = hours(startHour = 12.0),
        )

        val past = assertNotNull(chart?.battery).past
        assertEquals(ChartPoint(-1f, 40), past.first())
        assertEquals(ChartPoint(0f, 41), past.last())
    }

    @Test
    fun `a night hour is 75 game seconds`() {
        val chart = simulationChart(
            past = listOf(sample(300.0 - 75.0, battery = 40)),
            forecast = emptyList(),
            nowSeconds = 300.0,
            elapsedHours = hours(startHour = 0.0),
        )

        assertEquals(ChartPoint(-1f, 40), assertNotNull(chart?.battery).past.single())
    }

    @Test
    fun `past keeps the last 12 hours, forecast the next 12`() {
        val now = 2000.0
        val chart = simulationChart(
            past = (0..20).map { sample(it * 100.0) },
            forecast = (20..40).map { sample(it * 100.0) },
            nowSeconds = now,
            elapsedHours = linear,
        )

        val battery = assertNotNull(chart?.battery)
        assertEquals((-12..0).map { it.toFloat() }, battery.past.map { it.hoursFromNow })
        assertEquals((0..12).map { it.toFloat() }, battery.forecast.map { it.hoursFromNow })
    }

    @Test
    fun `the forecast line starts where the past ends`() {
        val chart = simulationChart(
            past = listOf(sample(500.0, battery = 60), sample(1000.0, battery = 55)),
            forecast = listOf(
                sample(900.0, battery = 10),
                sample(1100.0, battery = 54),
                sample(1200.0, battery = 53),
            ),
            nowSeconds = 1050.0,
            elapsedHours = linear,
        )

        val battery = assertNotNull(chart?.battery)
        assertEquals(battery.past.last(), battery.forecast.first())
        assertEquals(listOf(55, 54, 53), battery.forecast.map { it.percent })
    }

    @Test
    fun `no battery and no water gives no chart`() {
        val chart = simulationChart(
            past = listOf(sample(0.0, battery = null)),
            forecast = listOf(sample(100.0, battery = null)),
            nowSeconds = 50.0,
            elapsedHours = linear,
        )

        assertNull(chart)
    }

    @Test
    fun `a plan with water only has a water line only`() {
        val chart = simulationChart(
            past = listOf(sample(0.0, battery = null, water = 70)),
            forecast = listOf(sample(100.0, battery = null, water = 65)),
            nowSeconds = 50.0,
            elapsedHours = linear,
        )

        assertNull(assertNotNull(chart).battery)
        val water = assertNotNull(chart.water)
        assertTrue(water.past.isNotEmpty() && water.forecast.isNotEmpty())
    }
}
