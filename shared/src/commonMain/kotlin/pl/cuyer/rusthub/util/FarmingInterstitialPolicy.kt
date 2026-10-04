package pl.cuyer.rusthub.util

/**
 * The pacing rules of the farming result interstitial, kept apart from the ad SDK, storage and
 * clock so they can be read and tested on their own. [FarmingInterstitialController] feeds it.
 *
 * Judged in this order:
 * 1. The first [Pacing.freeSolves] completed calculations on an install never lead to an ad.
 *    None by default since 1.8.39: the first plan was free until then, so a new install's ad
 *    came only after its second calculation; Remote Config can bring free plans back.
 * 2. At most one per [Pacing.minIntervalMs]. Ten minutes by default, the AdMob unit's own
 *    frequency cap, so a show is never attempted only for the request to be refused.
 * 3. At most [Pacing.maxPerDay] per rolling 24 hours, so an evening of planning costs a few ads,
 *    not one every ten minutes.
 * 4. Only an ad that has already loaded; nobody waits for one.
 *
 * Remote Config tunes the three numbers (the ADS_FARMING_* keys in [RemoteConfigKeys]); zero
 * turns the interval or the daily cap off.
 */
internal object FarmingInterstitialPolicy {

    const val DEFAULT_MIN_INTERVAL_MINUTES = 10L
    const val DEFAULT_MAX_PER_DAY = 3L
    const val DEFAULT_FREE_SOLVES = 0L

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24L * 60L * MINUTE_MS

    /** Far more than any sane daily cap: all that is kept of the show history. */
    private const val MAX_KEPT_SHOWS = 50

    data class Pacing(
        val minIntervalMs: Long,
        val maxPerDay: Long,
        val freeSolves: Long,
    )

    enum class Outcome(val analyticsName: String) {
        Show("shown"),
        FirstPlans("first_plans"),
        Cooldown("cooldown"),
        DailyCap("daily_cap"),
        NotReady("not_ready"),
    }

    /** Remote Config values as read; negative ones count as zero. */
    fun pacing(minIntervalMinutes: Long, maxPerDay: Long, freeSolves: Long): Pacing = Pacing(
        minIntervalMs = minIntervalMinutes.coerceAtLeast(0L) * MINUTE_MS,
        maxPerDay = maxPerDay.coerceAtLeast(0L),
        freeSolves = freeSolves.coerceAtLeast(0L),
    )

    fun decide(
        nowMs: Long,
        completedSolves: Long,
        recentShowsMs: List<Long>,
        pacing: Pacing,
        adReady: Boolean,
    ): Outcome {
        if (completedSolves <= pacing.freeSolves) return Outcome.FirstPlans
        val shows = inLastDay(nowMs, recentShowsMs)
        val last = shows.maxOrNull()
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
