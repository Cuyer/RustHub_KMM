package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier

private const val TAG = "ads_diag_farming_result"

private const val REASON_NOT_ELIGIBLE = "not_eligible"
private const val REASON_NOT_READY = "not_ready"

/**
 * Decides whether the `AdPlacement.FARMING_RESULT` interstitial runs, and
 * when. A finished solve ARMS it; the ad is shown on the next transition out
 * of the Farming tab, never over the plan the reader just asked for. AdMob's
 * placement guidance wants interstitials at logical breaks between pages,
 * not landing on a task in progress, and a player who taps Solve and gets a
 * full-screen ad instead of the plan reads it as a toll however quickly the
 * plan follows. Farming stays free, so the plan is never withheld, and the
 * guards keep the interruption rare — never after the first solve of the
 * process, and never when no ad is loaded.
 *
 * The gap between two shows is not enforced here. The AdMob unit carries its
 * own 10-minute frequency cap, so a request made inside that window comes back
 * unfilled, [InterstitialAdManager.isReady] stays false and the placement is
 * skipped on its own. Duplicating that as an app-side timer would only make
 * the effective cap the longer of the two and hide where the pacing is
 * actually configured.
 *
 * Register as a singleton: the solve counter is what keeps the first result of
 * a session ad-free, and a new instance per screen would restart it.
 */
class FarmingInterstitialController(
    private val interstitialAdManager: InterstitialAdManager,
) {

    private var completedSolves = 0

    /** Set by a finished solve, spent by the next tab transition. */
    private var armed = false

    /**
     * A breeding plan was just revealed. Counts the solve and arms the
     * placement for the next transition; the plan itself is never gated.
     */
    fun onSolveCompleted() {
        completedSolves++
        armed = completedSolves > 1
        Napier.d(tag = TAG, message = "solve completed: solve=$completedSolves armed=$armed")
        // The load starts here, when there is a transition to show it on, not
        // at consent for every session. The plan is read for a while before
        // the tab changes, which is normally enough for the load; if it is
        // not, the transition is skipped and no unshown load has happened.
        if (armed) interstitialAdManager.startPreloading()
    }

    /**
     * The user is leaving the Farming tab. Shows the interstitial if a solve
     * armed it, then disarms either way. [onFinished] runs exactly once on
     * every path — shown and dismissed, show failed, no ad ready, not armed,
     * or suppressed by a guard.
     *
     * [canShowAds] is the caller's consent and entitlement verdict; this class
     * deliberately does not re-derive it.
     */
    fun showIfArmed(
        activity: Any,
        canShowAds: Boolean,
        onFinished: () -> Unit,
    ) {
        if (!armed) {
            onFinished()
            return
        }
        armed = false
        suppressionReason(canShowAds)?.let { reason ->
            Napier.d(tag = TAG, message = "suppressed: reason=$reason solve=$completedSolves")
            // Nothing loaded is the expected state right after a show, while
            // the frequency cap is still answering with no fill. The manager's
            // own retry ladder is bounded and will have given up by now, so
            // ask again here: this is what re-enters it once the window has
            // passed, and without it the placement would show once per session.
            if (reason == REASON_NOT_READY) interstitialAdManager.startPreloading()
            onFinished()
            return
        }
        interstitialAdManager.showAd(
            activity = activity,
            onDismissed = {
                Napier.d(tag = TAG, message = "shown: solve=$completedSolves")
                onFinished()
            },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "show failed: $reason")
                onFinished()
            },
        )
    }

    private fun suppressionReason(canShowAds: Boolean): String? {
        return when {
            !canShowAds -> REASON_NOT_ELIGIBLE
            !interstitialAdManager.isReady.value -> REASON_NOT_READY
            else -> null
        }
    }
}
