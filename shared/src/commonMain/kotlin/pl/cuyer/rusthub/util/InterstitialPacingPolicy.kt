package pl.cuyer.rusthub.util

/**
 * The pacing rules of the interstitials, kept apart from the ad SDK, storage and clock so they
 * can be read and tested on their own. [FarmingInterstitialController] (Farming's result) and
 * [ElectricityInterstitialController] (the electricity planner) feed it, each with its own
 * counters.
 *
 * Judged in this order:
 * 1. The first [Pacing.freeSessions] completed sessions on an install (a Farming calculation, a
 *    planner session) never lead to an ad. None in [DEFAULT]: Farming's first plan was free
 *    until 1.8.39.
 * 2. At most one per [Pacing.minIntervalMs], counting the other feature's shows too, so two
 *    interstitials never come back to back. Ten minutes by default, the AdMob unit's own
 *    frequency cap, so a show is never attempted only for the request to be refused.
 * 3. At most [Pacing.maxPerDay] of this feature's own per rolling 24 hours, so an evening of
 *    planning costs a few ads, not one every ten minutes.
 * 4. Only an ad that has already loaded; nobody waits for one.
 *
 * Both features run on [DEFAULT]; zero turns the interval or the daily cap off.
 */
internal object InterstitialPacingPolicy {

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24L * 60L * MINUTE_MS

    /** Far more than any sane daily cap: all that is kept of the show history. */
    private const val MAX_KEPT_SHOWS = 50

    data class Pacing(
        val minIntervalMs: Long,
        val maxPerDay: Long,
        val freeSessions: Long,
    )

    enum class Outcome(val analyticsName: String) {
        Show("shown"),
        FirstPlans("first_plans"),
        Cooldown("cooldown"),
        DailyCap("daily_cap"),
        NotReady("not_ready"),
    }

    /** Ten minutes between any two interstitials, three a day per feature, no free sessions. */
    val DEFAULT = Pacing(minIntervalMs = 10L * MINUTE_MS, maxPerDay = 3L, freeSessions = 0L)

    /**
     * [recentShowsMs] are this feature's shows; [otherShowsMs] the other feature's, which count
     * toward the cooldown only, so neither feature's daily cap changes.
     */
    fun decide(
        nowMs: Long,
        completedSessions: Long,
        recentShowsMs: List<Long>,
        otherShowsMs: List<Long> = emptyList(),
        pacing: Pacing,
        adReady: Boolean,
    ): Outcome {
        if (completedSessions <= pacing.freeSessions) return Outcome.FirstPlans
        val shows = inLastDay(nowMs, recentShowsMs)
        val last = (shows + inLastDay(nowMs, otherShowsMs)).maxOrNull()
        if (last != null && pacing.minIntervalMs > 0L && nowMs - last < pacing.minIntervalMs) {
            return Outcome.Cooldown
        }
        if (pacing.maxPerDay > 0L && shows.size >= pacing.maxPerDay) return Outcome.DailyCap
        return if (adReady) Outcome.Show else Outcome.NotReady
    }

    /** The show history with [nowMs] added and anything older than a day dropped. */
    fun withShow(nowMs: Long, recentShowsMs: List<Long>): List<Long> =
        (inLastDay(nowMs, recentShowsMs) + nowMs).takeLast(MAX_KEPT_SHOWS)

    /**
     * Shows inside the last 24 hours. One stamped in the future (the clock was set back) is
     * dropped rather than kept, so a changed clock can cost a show but never blocks them for good.
     */
    private fun inLastDay(nowMs: Long, showsMs: List<Long>): List<Long> =
        showsMs.filter { it <= nowMs && nowMs - it < DAY_MS }
}
