package pl.cuyer.rusthub.util

import kotlin.test.Test
import kotlin.test.assertEquals
import pl.cuyer.rusthub.util.FarmingInterstitialPolicy.Outcome
import pl.cuyer.rusthub.util.FarmingInterstitialPolicy.Pacing

class FarmingInterstitialPolicyTest {

    private val minute = 60_000L
    private val hour = 60L * minute
    private val now = 1_800_000_000_000L
    private val defaults = FarmingInterstitialPolicy.pacing(
        minIntervalMinutes = FarmingInterstitialPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
        maxPerDay = FarmingInterstitialPolicy.DEFAULT_MAX_PER_DAY,
        freeSolves = FarmingInterstitialPolicy.DEFAULT_FREE_SOLVES,
    )

    private fun decide(
        solves: Long = 5L,
        shows: List<Long> = emptyList(),
        pacing: Pacing = defaults,
        ready: Boolean = true,
    ): Outcome = FarmingInterstitialPolicy.decide(now, solves, shows, pacing, ready)

    @Test
    fun firstPlanOnAnInstallCanShow() {
        assertEquals(Outcome.Show, decide(solves = 1L))
    }

    @Test
    fun freePlansFromRemoteConfigKeepTheFirstPlansFreeOfAds() {
        val oneFree = FarmingInterstitialPolicy.pacing(
            minIntervalMinutes = FarmingInterstitialPolicy.DEFAULT_MIN_INTERVAL_MINUTES,
            maxPerDay = FarmingInterstitialPolicy.DEFAULT_MAX_PER_DAY,
            freeSolves = 1L,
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
        val off = FarmingInterstitialPolicy.pacing(0L, 0L, 0L)
        val shows = listOf(now - 4L * minute, now - 3L * minute, now - 2L * minute, now - minute)
        assertEquals(Outcome.Show, decide(solves = 1L, shows = shows, pacing = off))
    }

    @Test
    fun negativeRemoteValuesCountAsZero() {
        assertEquals(Pacing(0L, 0L, 0L), FarmingInterstitialPolicy.pacing(-5L, -1L, -2L))
    }

    @Test
    fun aShowStampedInTheFutureIsIgnored() {
        assertEquals(Outcome.Show, decide(shows = listOf(now + hour)))
    }

    @Test
    fun recordingAShowDropsEntriesOlderThanADay() {
        assertEquals(
            listOf(now - hour, now),
            FarmingInterstitialPolicy.withShow(now, listOf(now - 25L * hour, now - hour)),
        )
    }
}
