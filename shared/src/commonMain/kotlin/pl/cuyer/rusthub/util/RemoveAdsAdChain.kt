package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

private const val TAG = "ads_diag_remove_ads_chain"

private const val FORMAT_REWARDED = "rewarded"
private const val FORMAT_REWARDED_INTERSTITIAL = "rewarded_interstitial"
private const val FORMAT_INTERSTITIAL = "interstitial"
private const val SOURCE_GRACE = "grace"

private const val REASON_NOT_READY = "not_ready"
private const val REASON_SHOW_FAILED = "show_failed"
private const val REASON_NO_AD_AVAILABLE = "no_ad_available"
private const val REASON_EARNED = "earned"
private const val REASON_WATCHED = "watched"

/**
 * Resolves a "remove ads" click into a definite outcome. The chain tries ad
 * formats in order of value — rewarded, then rewarded interstitial, then
 * plain interstitial — and if none can be shown because the loader failed
 * (no fill, still loading, SDK show error), it grants the ad-free window
 * anyway: the user asked to watch an ad and the app couldn't deliver one,
 * which is never the user's fault.
 *
 * The single outcome that does NOT grant is the user closing a rewarded
 * format early without earning the reward — that is their own choice and
 * ends the flow without falling further down the chain.
 *
 * Every stage transition and outcome is logged to analytics
 * ([AnalyticsEvent.RemoveAdsFallback], [AnalyticsEvent.RemoveAdsGranted],
 * [AnalyticsEvent.RemoveAdsDeclined]) on top of the per-format load/show
 * events emitted by the managers themselves.
 */
class RemoveAdsAdChain(
    private val rewardedAdManager: RewardedAdManager,
    private val rewardedInterstitialAdManager: RewardedInterstitialAdManager,
    private val interstitialAdManager: InterstitialAdManager,
    private val analytics: AppAnalytics,
) {

    /** Pre-load every format so a fallback is usually warm when needed. */
    fun startPreloading() {
        rewardedAdManager.startPreloading()
        rewardedInterstitialAdManager.startPreloading()
        interstitialAdManager.startPreloading()
    }

    /**
     * Run the chain. Exactly one of the callbacks fires:
     * - [onGranted] with the suppression duration — an ad was completed, or
     *   nothing could be shown and the window is granted as grace.
     * - [onDeclined] — the user dismissed a rewarded format without earning
     *   the reward.
     */
    fun requestRemoveAds(
        activity: Any,
        onGranted: (durationMs: Long) -> Unit,
        onDeclined: () -> Unit,
    ) {
        tryRewarded(activity, onGranted, onDeclined)
    }

    private fun tryRewarded(
        activity: Any,
        onGranted: (durationMs: Long) -> Unit,
        onDeclined: () -> Unit,
    ) {
        if (!rewardedAdManager.isReady.value) {
            fallback(FORMAT_REWARDED, REASON_NOT_READY)
            tryRewardedInterstitial(activity, onGranted, onDeclined)
            return
        }
        rewardedAdManager.showAd(
            activity = activity,
            onRewarded = { durationMs -> grant(FORMAT_REWARDED, REASON_EARNED, durationMs, onGranted) },
            onDismissed = { decline(FORMAT_REWARDED, onDeclined) },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "rewarded show failed: $reason")
                fallback(FORMAT_REWARDED, REASON_SHOW_FAILED)
                tryRewardedInterstitial(activity, onGranted, onDeclined)
            },
        )
    }

    private fun tryRewardedInterstitial(
        activity: Any,
        onGranted: (durationMs: Long) -> Unit,
        onDeclined: () -> Unit,
    ) {
        if (!rewardedInterstitialAdManager.isReady.value) {
            fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_NOT_READY)
            tryInterstitial(activity, onGranted, lastReason = REASON_NO_AD_AVAILABLE)
            return
        }
        rewardedInterstitialAdManager.showAd(
            activity = activity,
            onRewarded = { durationMs ->
                grant(FORMAT_REWARDED_INTERSTITIAL, REASON_EARNED, durationMs, onGranted)
            },
            onDismissed = { decline(FORMAT_REWARDED_INTERSTITIAL, onDeclined) },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "rewarded interstitial show failed: $reason")
                fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_SHOW_FAILED)
                tryInterstitial(activity, onGranted, lastReason = REASON_SHOW_FAILED)
            },
        )
    }

    private fun tryInterstitial(
        activity: Any,
        onGranted: (durationMs: Long) -> Unit,
        lastReason: String,
    ) {
        if (!interstitialAdManager.isReady.value) {
            fallback(FORMAT_INTERSTITIAL, REASON_NOT_READY)
            grant(SOURCE_GRACE, lastReason, RewardedAdManager.AD_FREE_DURATION_MS, onGranted)
            return
        }
        interstitialAdManager.showAd(
            activity = activity,
            // Interstitials carry no reward callback: completing the
            // show-and-dismiss cycle is the user "paying" for the window.
            onDismissed = {
                grant(
                    FORMAT_INTERSTITIAL,
                    REASON_WATCHED,
                    RewardedAdManager.AD_FREE_DURATION_MS,
                    onGranted,
                )
            },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "interstitial show failed: $reason")
                fallback(FORMAT_INTERSTITIAL, REASON_SHOW_FAILED)
                grant(SOURCE_GRACE, REASON_SHOW_FAILED, RewardedAdManager.AD_FREE_DURATION_MS, onGranted)
            },
        )
    }

    private fun fallback(fromFormat: String, reason: String) {
        Napier.d(tag = TAG, message = "fallback: from=$fromFormat reason=$reason")
        analytics.log(AnalyticsEvent.RemoveAdsFallback(fromFormat, reason))
    }

    private fun grant(
        source: String,
        reason: String,
        durationMs: Long,
        onGranted: (durationMs: Long) -> Unit,
    ) {
        Napier.d(tag = TAG, message = "granted: source=$source reason=$reason durationMs=$durationMs")
        analytics.log(AnalyticsEvent.RemoveAdsGranted(source, reason))
        onGranted(durationMs)
    }

    private fun decline(format: String, onDeclined: () -> Unit) {
        Napier.d(tag = TAG, message = "declined: format=$format")
        analytics.log(AnalyticsEvent.RemoveAdsDeclined(format))
        onDeclined()
    }
}
