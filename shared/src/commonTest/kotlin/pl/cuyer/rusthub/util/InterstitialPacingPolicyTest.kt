package pl.cuyer.rusthub.util

import kotlin.test.Test
import kotlin.test.assertEquals
import pl.cuyer.rusthub.util.InterstitialPacingPolicy.Outcome
import pl.cuyer.rusthub.util.InterstitialPacingPolicy.Pacing

class InterstitialPacingPolicyTest {

    private val minute = 60_000L
    private val hour = 60L * minute
    private val now = 1_800_000_000_000L
    private val defaults = InterstitialPacingPolicy.pacing(
        minIntervalMinutes = InterstitialPacingPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
        maxPerDay = InterstitialPacingPolicy.DEFAULT_MAX_PER_DAY,
        freeSessions = InterstitialPacingPolicy.DEFAULT_FREE_SESSIONS,
    )

    private fun decide(
        solves: Long = 5L,
        shows: List<Long> = emptyList(),
        others: List<Long> = emptyList(),
        pacing: Pacing = defaults,
        ready: Boolean = true,
    ): Outcome = InterstitialPacingPolicy.decide(
        nowMs = now,
        completedSessions = solves,
        recentShowsMs = shows,
        otherShowsMs = others,
        pacing = pacing,
        adReady = ready,
    )

    @Test
    fun firstPlanOnAnInstallCanShow() {
        assertEquals(Outcome.Show, decide(solves = 1L))
    }

    @Test
    fun freePlansFromRemoteConfigKeepTheFirstPlansFreeOfAds() {
        val oneFree = InterstitialPacingPolicy.pacing(
            minIntervalMinutes = InterstitialPacingPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
            maxPerDay = InterstitialPacingPolicy.DEFAULT_MAX_PER_DAY,
            freeSessions = 1L,
        )
        assertEquals(Outcome.FirstPlans, decide(solves = 1L, pacing = oneFree))
        assertEquals(Outcome.Show, decide(solves = 2L, pacing = oneFree))
    }

    @Test
    fun insideTheIntervalIsACooldown() {
        assertEquals(Outcome.Cooldown, decide(shows = listOf(now - 9L * minute)))
    }

    @Test
    fun onceTheIntervalHasPassedItCanShow() {
        assertEquals(Outcome.Show, decide(shows = listOf(now - 10L * minute)))
    }

    @Test
    fun theDailyCapCountsTheLast24Hours() {
        val shows = listOf(now - 5L * hour, now - 3L * hour, now - hour)
        assertEquals(Outcome.DailyCap, decide(shows = shows))
    }

    @Test
    fun showsOlderThanADayDoNotCountTowardsTheCap() {
        val shows = listOf(now - 25L * hour, now - 3L * hour, now - hour)
        assertEquals(Outcome.Show, decide(shows = shows))
    }

    @Test
    fun anAdStillLoadingIsNotReady() {
        assertEquals(Outcome.NotReady, decide(ready = false))
    }

    @Test
    fun pacingIsJudgedBeforeReadiness() {
        assertEquals(Outcome.Cooldown, decide(shows = listOf(now - minute), ready = false))
    }

    @Test
    fun zeroTurnsTheIntervalAndTheCapOff() {
        val off = InterstitialPacingPolicy.pacing(0L, 0L, 0L)
        val shows = listOf(now - 4L * minute, now - 3L * minute, now - 2L * minute, now - minute)
        assertEquals(Outcome.Show, decide(solves = 1L, shows = shows, pacing = off))
    }

    @Test
    fun negativeRemoteValuesCountAsZero() {
        assertEquals(Pacing(0L, 0L, 0L), InterstitialPacingPolicy.pacing(-5L, -1L, -2L))
    }

    @Test
    fun aShowStampedInTheFutureIsIgnored() {
        assertEquals(Outcome.Show, decide(shows = listOf(now + hour)))
    }

    @Test
    fun `another feature's show inside the interval is a cooldown`() {
        assertEquals(Outcome.Cooldown, decide(others = listOf(now - 9L * minute)))
        assertEquals(Outcome.Show, decide(others = listOf(now - 10L * minute)))
    }

    @Test
    fun `another feature's shows never count toward the daily cap`() {
        val others = listOf(now - 5L * hour, now - 3L * hour, now - hour)
        assertEquals(Outcome.Show, decide(others = others))
        val own = listOf(now - 5L * hour, now - 3L * hour)
        assertEquals(Outcome.Show, decide(shows = own, others = listOf(now - hour)))
    }

    @Test
    fun recordingAShowDropsEntriesOlderThanADay() {
        assertEquals(
            listOf(now - hour, now),
            InterstitialPacingPolicy.withShow(now, listOf(now - 25L * hour, now - hour)),
        )
    }
}
