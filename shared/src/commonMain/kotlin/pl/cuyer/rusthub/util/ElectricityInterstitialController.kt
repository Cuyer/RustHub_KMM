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

private const val TAG = "ads_diag_electricity_plan"

/**
 * Decides whether the `AdPlacement.ELECTRICITY_PLAN` interstitial runs, and when (spec §7).
 *
 * An editor session that changed the plan or ran a simulation makes leaving the editor an
 * opportunity: the ad covers where the player is heading, never the plan in front of them.
 * Opening another plan's editor from this one (a duplicate) is not leaving.
 *
 * How often is [InterstitialPacingPolicy]'s call with the ADS_ELECTRICITY_* numbers from Remote
 * Config, and Farming's last show counts toward the cooldown, so two interstitials never come
 * back to back. It mirrors [FarmingInterstitialController] and shares its ad manager.
 *
 * Register as a singleton: the arming and the eligibility it holds outlive the editor screen.
 */
class ElectricityInterstitialController(
    private val interstitialAdManager: InterstitialAdManager,
    private val pacingStorage: ElectricityInterstitialPacingStorage,
    /** Farming's shows, which count toward the planner's cooldown. */
    private val farmingStorage: FarmingInterstitialPacingStorage,
    private val remoteConfig: RemoteConfig,
    private val analytics: AppAnalytics,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    /** An editor session engaged since the player last left the editor. */
    @Volatile
    private var armed = false

    /** The consent and entitlement verdict of the ELECTRICITY_PLAN placement. */
    @Volatile
    private var canShowAds = false

    fun updateEligibility(canShowAds: Boolean) {
        this.canShowAds = canShowAds
    }

    /**
     * The player edited the plan or started a simulation. Counts the session for the install,
     * makes leaving the editor an opportunity, and starts a load when that could show an ad.
     */
    fun onSessionEngaged() {
        armed = true
        scope.launch {
            val completedSessions = pacingStorage.addCompletedSession()
            val next = InterstitialPacingPolicy.decide(
                nowMs = nowMs(),
                completedSessions = completedSessions,
                recentShowsMs = pacingStorage.getRecentShows(),
                otherShowsMs = farmingStorage.getRecentShows(),
                pacing = pacing(),
                adReady = true,
            )
            Napier.d(
                tag = TAG,
                message = "session engaged: sessions=$completedSessions canShowAds=$canShowAds " +
                    "next=${next.analyticsName}",
            )
            if (canShowAds && next == Outcome.Show) {
                // GMA wants its load calls on the main thread.
                withContext(Dispatchers.Main) { interstitialAdManager.startPreloading() }
            }
        }
    }

    /** The player left the editor. Call on the main thread; the show happens here. */
    suspend fun onLeftEditor(activity: Any) {
        if (!armed) return
        armed = false
        if (!canShowAds) return
        val now = nowMs()
        val recentShows = pacingStorage.getRecentShows()
        val outcome = InterstitialPacingPolicy.decide(
            nowMs = now,
            completedSessions = pacingStorage.getCompletedSessions(),
            recentShowsMs = recentShows,
            otherShowsMs = farmingStorage.getRecentShows(),
            pacing = pacing(),
            adReady = interstitialAdManager.isReady.value,
        )
        Napier.d(tag = TAG, message = "left editor: outcome=${outcome.analyticsName}")
        analytics.log(AnalyticsEvent.ElectricityInterstitialOpportunity(outcome.analyticsName))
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

    /** Navigation the player did not choose (a notification tap) took them out of the editor. */
    fun onExternalNavigation() {
        armed = false
    }

    private fun pacing(): InterstitialPacingPolicy.Pacing = InterstitialPacingPolicy.pacing(
        minIntervalMinutes =
            remoteConfig.getLong(RemoteConfigKeys.ADS_ELECTRICITY_MIN_INTERVAL_MINUTES),
        maxPerDay = remoteConfig.getLong(RemoteConfigKeys.ADS_ELECTRICITY_MAX_PER_DAY),
        freeSessions = remoteConfig.getLong(RemoteConfigKeys.ADS_ELECTRICITY_FREE_SESSIONS),
    )

    private fun nowMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
