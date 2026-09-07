package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier

private const val TAG = "ads_diag_farming_result"

private const val REASON_NOT_ELIGIBLE = "not_eligible"
private const val REASON_FIRST_SOLVE = "first_solve"
private const val REASON_NOT_READY = "not_ready"

/**
 * Decides whether the `AdPlacement.FARMING_RESULT` interstitial runs at the
 * moment a breeding plan is revealed. Farming stays free, so the ad is never a
 * toll on the result: the plan is handed over on every path, and the guards
 * here keep the interruption rare — never on the first solve of the process,
 * and never when no ad is loaded.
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

    /**
     * Warm the interstitial. Call once ads are known to be requestable — an
     * unconditional preload would fire an ad request while the consent form
     * may still be on top of the user.
     */
    fun startPreloading() {
        interstitialAdManager.startPreloading()
    }

    /**
     * Resolve the ad decision for a finished solve. [onFinished] runs exactly
     * once on every path — shown and dismissed, show failed, no ad ready, or
     * suppressed by a guard — so the plan is never withheld because of an ad.
     *
     * [canShowAds] is the caller's consent and entitlement verdict; this class
     * deliberately does not re-derive it.
     */
    fun onSolveCompleted(
        activity: Any,
        canShowAds: Boolean,
        onFinished: () -> Unit,
    ) {
        completedSolves++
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
            completedSolves <= 1 -> REASON_FIRST_SOLVE
            !interstitialAdManager.isReady.value -> REASON_NOT_READY
            else -> null
        }
    }
}
