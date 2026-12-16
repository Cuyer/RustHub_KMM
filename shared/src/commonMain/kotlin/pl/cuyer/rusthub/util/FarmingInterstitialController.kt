package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.InterstitialPacingPolicy.Outcome

private const val TAG = "ads_diag_farming_result"

/**
 * Decides whether the `AdPlacement.FARMING_RESULT` interstitial runs, and when.
 *
 * A finished calculation makes the next exit from the Farming tab an opportunity: the ad covers
 * the tab the player is heading to, never the plan they just asked for. AdMob's placement
 * guidance wants interstitials at logical breaks between tasks, and finishing a plan and moving
 * on is that break. Farming stays free, so the plan itself is never withheld.
 *
 * How often is [InterstitialPacingPolicy]'s call, with its numbers from Remote Config: from the
 * first plan on, at most one per ten minutes and three a day by default. The rules this
 * replaced - never the first plan of a process, only a second different plan, only a bar tap
 * out of the tab, loading only after that second plan - met players who use the calculator a
 * few times a day three or four times a week.
 *
 * Register as a singleton: the arming and the eligibility it holds outlive the Farming screen.
 */
class FarmingInterstitialController(
    private val interstitialAdManager: InterstitialAdManager,
    private val pacingStorage: FarmingInterstitialPacingStorage,
    /** The planner's shows, which count toward Farming's cooldown (spec §7). */
    private val electricityStorage: ElectricityInterstitialPacingStorage,
    private val remoteConfig: RemoteConfig,
    private val analytics: AppAnalytics,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** A calculation finished since the reader last left Farming. */
    @Volatile
    private var armed = false

    /** The consent and entitlement verdict of the FARMING_RESULT placement. */
    @Volatile
    private var canShowAds = false

    fun updateEligibility(canShowAds: Boolean) {
        this.canShowAds = canShowAds
    }

    /**
     * A plan was just put on screen. Counts it for the install, makes the next exit from Farming
     * an opportunity, and starts a load when that exit could show an ad, so one is ready by then.
     */
    fun onSolveCompleted() {
        armed = true
        scope.launch {
            val completedSolves = pacingStorage.addCompletedSolve()
            val next = InterstitialPacingPolicy.decide(
                nowMs = nowMs(),
                completedSessions = completedSolves,
                recentShowsMs = pacingStorage.getRecentShows(),
                otherShowsMs = electricityStorage.getRecentShows(),
                pacing = pacing(),
                adReady = true,
            )
            Napier.d(
                tag = TAG,
                message = "solve completed: solves=$completedSolves canShowAds=$canShowAds " +
                    "next=${next.analyticsName}",
            )
            if (canShowAds && next == Outcome.Show) {
                // A no-op while a fresh ad is held or loading; an ad past its
                // hour is dropped and replaced. GMA wants its load calls on
                // the main thread.
                withContext(Dispatchers.Main) { interstitialAdManager.startPreloading() }
            }
        }
    }

    /**
     * The reader left the Farming tab. [towardsTab] is false for Settings, the paywall and
     * sign-in: no ad on the way there, and the arming waits for an exit to a tab. Call on the
     * main thread; the show happens here.
     */
    suspend fun onLeftFarming(activity: Any, towardsTab: Boolean) {
        if (!armed || !towardsTab) return
        armed = false
        if (!canShowAds) return
        val now = nowMs()
        val recentShows = pacingStorage.getRecentShows()
        val outcome = InterstitialPacingPolicy.decide(
            nowMs = now,
            completedSessions = pacingStorage.getCompletedSolves(),
            recentShowsMs = recentShows,
            otherShowsMs = electricityStorage.getRecentShows(),
            pacing = pacing(),
            adReady = interstitialAdManager.isReady.value,
        )
        Napier.d(tag = TAG, message = "left farming: outcome=${outcome.analyticsName}")
        analytics.log(AnalyticsEvent.FarmingInterstitialOpportunity(outcome.analyticsName))
        if (outcome != Outcome.Show) return
        // Written before the show, so a process killed behind the ad still counts it.
        pacingStorage.setRecentShows(InterstitialPacingPolicy.withShow(now, recentShows))
        interstitialAdManager.showAd(
            activity = activity,
            onDismissed = { Napier.d(tag = TAG, message = "shown") },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "show failed: $reason")
                // It never appeared, so it must not count against the pacing.
                scope.launch { pacingStorage.setRecentShows(recentShows) }
            },
        )
    }

    /** Navigation the reader did not choose - a notification tap - took them out of Farming. */
    fun onExternalNavigation() {
        armed = false
    }

    private fun pacing(): InterstitialPacingPolicy.Pacing = InterstitialPacingPolicy.pacing(
        minIntervalMinutes = remoteConfig.getLong(RemoteConfigKeys.ADS_FARMING_MIN_INTERVAL_MINUTES),
        maxPerDay = remoteConfig.getLong(RemoteConfigKeys.ADS_FARMING_MAX_PER_DAY),
        freeSessions = remoteConfig.getLong(RemoteConfigKeys.ADS_FARMING_FREE_SOLVES),
    )

    private fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
