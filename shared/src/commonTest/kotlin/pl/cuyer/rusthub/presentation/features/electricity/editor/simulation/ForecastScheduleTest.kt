package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.data.electricity.engine.GameClock
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When simulation mode asks for a new forecast (plan ruling 3). */
class ForecastScheduleTest {

    private val clock = GameClock(ElectricityRules.Default, startHour = 12.0)
    private val schedule = ForecastSchedule(debounceMs = 300)

    private fun due(last: Double?, now: Double, dirtySince: Long? = null, nowMs: Long = 0) =
        schedule.due(last, now, dirtySince, nowMs, clock::elapsedHours)

    @Test
    fun `a start is due`() {
        assertTrue(due(last = null, now = 0.0))
    }

    @Test
    fun `an action is due after the debounce, not before`() {
        assertFalse(due(last = 0.0, now = 10.0, dirtySince = 1_000, nowMs = 1_299))
        assertTrue(due(last = 0.0, now = 10.0, dirtySince = 1_000, nowMs = 1_300))
    }

    @Test
    fun `twelve game hours past the last forecast is due`() {
        assertTrue(due(last = 0.0, now = clock.gameSecondsAfterHours(12.0)))
    }

    @Test
    fun `eleven is not`() {
        assertFalse(due(last = 0.0, now = clock.gameSecondsAfterHours(11.0)))
    }
}
