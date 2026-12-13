package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §4.1, the clock rows. */
class GameClockTest {

    private fun clock(startHour: Double) = GameClock(ElectricityRules.Default, startHour)

    @Test
    fun `start hour is the first hour`() {
        assertEquals(12.0, clock(12.0).hourOfDay(0.0))
        assertEquals(6.5, clock(6.5).hourOfDay(0.0))
        assertEquals(21.25, clock(21.25).hourOfDay(0.0))
    }

    @Test
    fun `one cycle later the hour repeats`() {
        val clock = clock(12.0)

        assertEquals(3600.0, clock.cycleSeconds)
        assertEquals(12.0, clock.hourOfDay(3600.0))
    }

    @Test
    fun `a day hour lasts 225 seconds`() {
        assertEquals(13.0, clock(12.0).hourOfDay(225.0))
    }

    @Test
    fun `a night hour lasts 75 seconds`() {
        assertEquals(1.0, clock(0.0).hourOfDay(75.0))
    }

    @Test
    fun `night hours last as doc §4 says`() {
        assertEquals(6.0, clock(18.0).hourOfDay(900.0))
    }

    @Test
    fun `the 1 h per second speed follows the hour`() {
        assertEquals(225.0, clock(12.0).gameSecondsPerHourAt(0.0))
        assertEquals(75.0, clock(0.0).gameSecondsPerHourAt(0.0))
        assertFalse(clock(12.0).isNight(0.0))
        assertTrue(clock(12.0).isNight(1350.0))
        assertTrue(clock(0.0).isNight(0.0))
    }

    @Test
    fun `elapsed hours run across the night`() {
        val clock = clock(12.0)

        assertEquals(1875.0, clock.gameSecondsAfterHours(13.0))
        assertEquals(13.0, clock.elapsedHours(1875.0))
        assertEquals(48.0, clock.elapsedHours(7200.0))
    }

    @Test
    fun `a start hour out of range wraps`() {
        assertEquals(6.0, clock(30.0).hourOfDay(0.0))
        assertEquals(23.0, clock(-1.0).hourOfDay(0.0))
    }
}
