package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val TAG = "ads_diag_farming_result"

private const val REASON_NOT_ELIGIBLE = "not_eligible"
private const val REASON_FIRST_SOLVE = "first_solve"
private const val REASON_COOLDOWN = "cooldown"
private const val REASON_NOT_READY = "not_ready"

/**
 * Decides whether the `AdPlacement.FARMING_RESULT` interstitial runs at the
 * moment a breeding plan is revealed. Farming stays free, so the ad is never a
 * toll on the result: the plan is handed over on every path, and the guards
 * here keep the interruption rare — never on the first solve of the process,
 * and never twice within [SHOW_COOLDOWN].
 *
 * Register as a singleton. The solve counter and the last-shown mark are the
 * whole of the frequency cap; a new instance per screen would show an ad on
 * every other solve.
 */
class FarmingInterstitialController(
    private val interstitialAdManager: InterstitialAdManager,
    // The manager already reports each interstitial load, show, dismiss and
    // failure. The guard decisions below are diagnostics only, so nothing
    // additional is worth reporting from here.
    private val analytics: AppAnalytics,
) {

    private var completedSolves = 0
    private var lastShownAt: TimeMark? = null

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
            onFinished()
            return
        }
        interstitialAdManager.showAd(
            activity = activity,
            onDismissed = {
                // Start the cooldown from the moment the user is back on the
                // plan, not from the moment the show was requested.
                lastShownAt = TimeSource.Monotonic.markNow()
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
        val sinceLastShow = lastShownAt?.elapsedNow()
        return when {
            !canShowAds -> REASON_NOT_ELIGIBLE
            completedSolves <= 1 -> REASON_FIRST_SOLVE
            sinceLastShow != null && sinceLastShow < SHOW_COOLDOWN -> REASON_COOLDOWN
            !interstitialAdManager.isReady.value -> REASON_NOT_READY
            else -> null
        }
    }

    companion object {
        /**
         * Minimum gap between two farming interstitials. A solve finishes in
         * seconds, so without the gap a user tuning their clone pool would be
         * interrupted on nearly every attempt.
         *
         * Measured against a monotonic mark rather than wall-clock time: a
         * clock jump backwards would otherwise wedge the cap indefinitely.
         */
        private val SHOW_COOLDOWN = 3.minutes
    }
}
