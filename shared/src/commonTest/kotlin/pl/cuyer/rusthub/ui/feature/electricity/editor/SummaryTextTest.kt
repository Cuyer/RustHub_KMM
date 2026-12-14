package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SummaryTextTest {

    @Test
    fun `the clock shows hours and minutes`() {
        assertEquals("12:00", formatClock(12.0))
        assertEquals("06:30", formatClock(6.5))
        assertEquals("23:59", formatClock(23.999))
        assertEquals("00:00", formatClock(0.0))
        // A picked 07:06 is stored as 7 + 6 / 60, a hair under 7.1 in binary.
        assertEquals("07:06", formatClock(7 + 6 / 60.0))
    }

    @Test
    fun `power shows generated and used`() {
        assertEquals("+40 / −10 rW", formatPower(PlanTotals(generatedRw = 40, usedRw = 10)))
        assertEquals("+0 / −0 rW", formatPower(PlanTotals()))
    }

    @Test
    fun `water shows ml per minute`() {
        val totals = PlanTotals(waterInPerSecond = 8.5, waterOutPerSecond = 2.0)

        assertEquals("+510 / −120 ml/min", formatWater(totals))
    }

    @Test
    fun `water is null when nothing makes or uses water`() {
        assertNull(formatWater(PlanTotals(generatedRw = 40, usedRw = 10)))
    }

    @Test
    fun `battery shows level with a trend arrow`() {
        assertEquals("▲ 78%", formatBattery(PlanTotals(batteryPercent = 78, batteryTrend = 1)))
        assertEquals("▼ 78%", formatBattery(PlanTotals(batteryPercent = 78, batteryTrend = -1)))
        assertEquals("78%", formatBattery(PlanTotals(batteryPercent = 78, batteryTrend = 0)))
        assertNull(formatBattery(PlanTotals()))
    }
}
