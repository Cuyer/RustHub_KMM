package pl.cuyer.rusthub.data.sync.background

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackgroundWorkEntryTest {

    @Test
    fun aDelayedReplaceIsDueAfterTheDelay() {
        val entry = BackgroundWorkEntry(oneTimeDueAt = 50L, attempts = 2)
            .enqueueReplacing(now = 100L, delaySeconds = 15L)

        assertFalse(entry.isDue(114L))
        assertTrue(entry.isDue(115L))
        assertEquals(0, entry.attempts)
    }

    @Test
    fun replacingEnqueueIsDueNowAndStartsTheBackoffOver() {
        val entry = BackgroundWorkEntry(oneTimeDueAt = 500L, attempts = 3)
            .enqueueReplacing(now = 100L)

        assertEquals(100L, entry.oneTimeDueAt)
        assertEquals(0, entry.attempts)
        assertTrue(entry.isDue(now = 100L))
    }

    @Test
    fun keepingEnqueueLeavesAQueuedRunAndItsBackoffAlone() {
        val queued = BackgroundWorkEntry(oneTimeDueAt = 500L, attempts = 2)

        assertEquals(queued, queued.enqueueKeeping(now = 100L))
        assertEquals(100L, BackgroundWorkEntry().enqueueKeeping(now = 100L).oneTimeDueAt)
    }

    @Test
    fun cancellingTheOneTimeRunKeepsThePeriodicSchedule() {
        // WorkManager.cancelUniqueWork on the one-time name: the queued run and
        // the backoff it earned go, a periodic schedule under the same kind
        // does not.
        val entry = BackgroundWorkEntry(oneTimeDueAt = 100L, periodicDueAt = 900L, attempts = 3)
            .cancelOneTime()

        assertNull(entry.oneTimeDueAt)
        assertEquals(900L, entry.periodicDueAt)
        assertEquals(0, entry.attempts)
        assertEquals(BackgroundWorkEntry(), BackgroundWorkEntry(oneTimeDueAt = 5L).cancelOneTime())
    }

    @Test
    fun periodicScheduleStartsOnePeriodOutAndArmingAgainKeepsIt() {
        val armed = BackgroundWorkEntry().armPeriodic(now = 100L, periodSeconds = 60L)

        assertEquals(160L, armed.periodicDueAt)
        assertFalse(armed.isDue(now = 159L))
        assertEquals(armed, armed.armPeriodic(now = 150L, periodSeconds = 60L))
    }

    @Test
    fun successSettlesWhatWasDueWhenTheRunStarted() {
        val entry = BackgroundWorkEntry(oneTimeDueAt = 100L, periodicDueAt = 90L, attempts = 2)
            .afterSuccess(startedAt = 100L, now = 120L, periodSeconds = 60L)

        assertNull(entry.oneTimeDueAt)
        assertEquals(180L, entry.periodicDueAt)
        assertEquals(0, entry.attempts)
    }

    @Test
    fun successKeepsWhatWasQueuedWhileTheRunWasInFlight() {
        val entry = BackgroundWorkEntry(oneTimeDueAt = 110L, periodicDueAt = 5_000L)
            .afterSuccess(startedAt = 100L, now = 120L, periodSeconds = 60L)

        assertEquals(110L, entry.oneTimeDueAt)
        assertEquals(5_000L, entry.periodicDueAt)
    }

    @Test
    fun successWithoutAPeriodDropsADuePeriodicTimeInsteadOfLooping() {
        val entry = BackgroundWorkEntry(periodicDueAt = 90L)
            .afterSuccess(startedAt = 100L, now = 120L, periodSeconds = null)

        assertNull(entry.nextDueAt)
    }

    @Test
    fun retryBringsBackOnlyWhatTheFailedRunCovered() {
        val entry = BackgroundWorkEntry(oneTimeDueAt = 100L, periodicDueAt = 5_000L, attempts = 1)
            .afterRetry(startedAt = 100L, now = 110L)

        assertEquals(2, entry.attempts)
        assertEquals(170L, entry.oneTimeDueAt)
        assertEquals(5_000L, entry.periodicDueAt)
    }

    @Test
    fun backoffDoublesFromThirtySecondsAndStopsAtFiveHours() {
        assertEquals(30L, BackgroundWorkEntry.backoffSeconds(1))
        assertEquals(60L, BackgroundWorkEntry.backoffSeconds(2))
        assertEquals(15_360L, BackgroundWorkEntry.backoffSeconds(10))
        assertEquals(18_000L, BackgroundWorkEntry.backoffSeconds(11))
        assertEquals(18_000L, BackgroundWorkEntry.backoffSeconds(10_000))
    }

    @Test
    fun nextDueIsTheEarlierScheduleAndNothingQueuedIsNeverDue() {
        assertEquals(70L, BackgroundWorkEntry(oneTimeDueAt = 90L, periodicDueAt = 70L).nextDueAt)
        assertFalse(BackgroundWorkEntry().isDue(now = Long.MAX_VALUE))
    }
}
