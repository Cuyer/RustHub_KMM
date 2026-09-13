package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent

private const val TAG = "ads_diag_remove_ads_chain"

private const val FORMAT_REWARDED = "rewarded"
private const val FORMAT_REWARDED_INTERSTITIAL = "rewarded_interstitial"
private const val SOURCE_GRACE = "grace"

private const val REASON_NOT_READY = "not_ready"
private const val REASON_SHOW_FAILED = "show_failed"
private const val REASON_NO_AD_AVAILABLE = "no_ad_available"
private const val REASON_EARNED = "earned"

/**
 * Why a suppression window was granted. The caller needs this to tell the user
 * the truth: a window earned by watching an ad and a window handed over because
 * the app could not deliver one are the same feature but not the same message,
 * and only the second one is an apology.
 */
enum class RemoveAdsGrant {
    /** The user watched an ad through to the reward. */
    EARNED,

    /** No ad could be shown at all — see [RemoveAdsAdChain.GRACE_DURATION_MS]. */
    GRACE,
}

/**
 * Resolves a "remove ads" click into a definite outcome. The chain tries the
 * two rewarded formats in order of value — rewarded, then rewarded
 * interstitial — and if neither can be shown because the loader failed (no
 * fill, still loading, SDK show error), it still grants a window: the user
 * asked to watch an ad and the app couldn't deliver one, which is never the
 * user's fault.
 *
 * Only rewarded formats, on purpose. A plain interstitial used to be the last
 * rung and paid the full window for being dismissed. The offer promises "a
 * short rewarded ad", and AdMob's rewards policy defines the reward mechanic
 * for rewarded units; paying a reward for a non-rewarded format is outside
 * it, and one policy strike is worth more than the rare extra impression.
 *
 * That grace window is deliberately much shorter than the earned one
 * ([GRACE_DURATION_MS] vs [RewardedAdManager.AD_FREE_DURATION_MS]). A grace
 * grant suppresses inventory while having generated no impression, so its
 * cost is pure — and because it is triggered by *failure to fill*, granting
 * the full window would pay out most generously in exactly the low-fill
 * markets where inventory is scarcest and the ad line matters most. Keeping
 * the goodwill while sizing the payout to what was actually earned is the
 * whole point of the split.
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
    private val analytics: AppAnalytics,
) {

    /** True while either format holds a creative that can be shown now. */
    val readiness: Flow<Boolean> = combine(
        rewardedAdManager.isReady,
        rewardedInterstitialAdManager.isReady,
    ) { rewarded, rewardedInterstitial -> rewarded || rewardedInterstitial }

    /**
     * Start loading the primary format. Called when the user shows intent -
     * the offer dialog opening, the Settings row - never at session start.
     *
     * The chain used to warm both formats for every user the moment consent
     * resolved. AdMob counted the result: roughly a third of the ads it filled
     * for this app were ever shown, and the unshown two thirds were these
     * fallbacks, loaded for a tap that almost never came and expired unseen.
     * Mediation partners score that load-to-show ratio too. So one load, on
     * intent, and the second format only if the first one fails.
     */
    fun prepare() {
        rewardedAdManager.startPreloading()
    }

    /**
     * [prepare], wait for a creative, then run the chain. Waits at most
     * [READY_TIMEOUT_MS]; stops early once every format has given up. Either
     * way [requestRemoveAds] resolves with whatever is ready, or the grace
     * grant, so the tap always ends in a definite outcome.
     */
    suspend fun requestRemoveAdsWhenReady(
        activity: Any,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        prepare()
        withTimeoutOrNull(READY_TIMEOUT_MS) {
            coroutineScope {
                val fallbackLoad = launch {
                    rewardedAdManager.loadFailed.first { it }
                    Napier.d(tag = TAG, message = "rewarded load failed; loading the fallback format")
                    rewardedInterstitialAdManager.startPreloading()
                }
                combine(
                    readiness,
                    rewardedAdManager.loadFailed,
                    rewardedInterstitialAdManager.loadFailed,
                ) { ready, rewardedFailed, fallbackFailed ->
                    ready || (rewardedFailed && fallbackFailed)
                }.first { it }
                fallbackLoad.cancel()
            }
        }
        requestRemoveAds(activity, onGranted, onDeclined)
    }

    /**
     * Run the chain. Exactly one of the callbacks fires:
     * - [onGranted] with the suppression duration and whether it was earned or
     *   granted as grace — an ad was completed, or nothing could be shown.
     * - [onDeclined] — the user dismissed a rewarded format without earning
     *   the reward.
     */
    fun requestRemoveAds(
        activity: Any,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        tryRewarded(activity, onGranted, onDeclined)
    }

    private fun tryRewarded(
        activity: Any,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        if (!rewardedAdManager.isReady.value) {
            fallback(FORMAT_REWARDED, REASON_NOT_READY)
            tryRewardedInterstitial(activity, onGranted, onDeclined)
            return
        }
        rewardedAdManager.showAd(
            activity = activity,
            onRewarded = { durationMs ->
                grant(FORMAT_REWARDED, REASON_EARNED, durationMs, RemoveAdsGrant.EARNED, onGranted)
            },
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
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        if (!rewardedInterstitialAdManager.isReady.value) {
            fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_NOT_READY)
            grant(SOURCE_GRACE, REASON_NO_AD_AVAILABLE, GRACE_DURATION_MS, RemoveAdsGrant.GRACE, onGranted)
            return
        }
        rewardedInterstitialAdManager.showAd(
            activity = activity,
            onRewarded = { durationMs ->
                grant(
                    FORMAT_REWARDED_INTERSTITIAL,
                    REASON_EARNED,
                    durationMs,
                    RemoveAdsGrant.EARNED,
                    onGranted,
                )
            },
            onDismissed = { decline(FORMAT_REWARDED_INTERSTITIAL, onDeclined) },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "rewarded interstitial show failed: $reason")
                fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_SHOW_FAILED)
                grant(SOURCE_GRACE, REASON_SHOW_FAILED, GRACE_DURATION_MS, RemoveAdsGrant.GRACE, onGranted)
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
        kind: RemoveAdsGrant,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
    ) {
        Napier.d(
            tag = TAG,
            message = "granted: source=$source reason=$reason durationMs=$durationMs kind=$kind",
        )
        analytics.log(AnalyticsEvent.RemoveAdsGranted(source, reason))
        onGranted(durationMs, kind)
    }

    private fun decline(format: String, onDeclined: () -> Unit) {
        Napier.d(tag = TAG, message = "declined: format=$format")
        analytics.log(AnalyticsEvent.RemoveAdsDeclined(format))
        onDeclined()
    }

    companion object {
        /**
         * Ad-free window granted when the chain could not show anything at
         * all. Long enough to cover the session the user was in — the
         * goodwill this exists for — and short enough that repeatedly failing
         * to fill cannot suppress a meaningful amount of inventory.
         */
        const val GRACE_DURATION_MS: Long = 2 * 60 * 60 * 1000L // 2 hours

        /**
         * How long a tap waits for a creative before the chain resolves with
         * what it has. A rewarded load normally lands in one to four seconds;
         * past this the network is the problem and the grace grant is fairer
         * than a spinner.
         */
        const val READY_TIMEOUT_MS: Long = 8_000L
    }
}
