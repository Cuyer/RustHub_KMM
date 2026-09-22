package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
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
 * How long a rewardless dismissal waits for the reward before the show counts
 * as declined. Google promises the reward before the dismissal only for its own
 * demand; the mediated networks (Meta, Liftoff, Unity, Yandex) report in the
 * order their adapter picks.
 */
internal const val LATE_REWARD_WAIT_MS: Long = 1_000L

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
 *
 * On iOS the rewarded interstitial is a stub that is never ready, so every iOS
 * run that gets past the rewarded stage also logs
 * `remove_ads_fallback(from=rewarded_interstitial, reason=not_ready)` before
 * the grace grant. That event is the stub, not a no-fill: read it per
 * platform. Skipping the stage cleanly needs a capability flag on
 * [RewardedInterstitialAdManager]; the chain cannot tell "unsupported" from
 * "failed to load" by the manager's state.
 */
class RemoveAdsAdChain(
    private val rewardedAdManager: RewardedAdManager,
    private val rewardedInterstitialAdManager: RewardedInterstitialAdManager,
    private val analytics: AppAnalytics,
) {

    /**
     * Load a creative for a tap on "watch", wait for it, then run the chain.
     * This is the only place either rewarded format is loaded, and only the
     * user asking to watch calls it: the banner offer, the Settings row and
     * the paywall.
     *
     * Every creative that fills and is never shown counts against the unit's
     * show rate, and mediation partners score it too. Warming both formats at
     * session start (to 1.8.25) left most filled ads unshown; loading when the
     * offer dialog opened (from 1.8.26) still paid for everyone who read the
     * offer and closed it, and every show was followed by a reload that the
     * 24-hour window it had just bought made useless. So: one request per
     * tap, the rewarded interstitial only once the rewarded request has
     * failed, and nothing after the show.
     *
     * Waits at most [READY_TIMEOUT_MS]; stops early once the formats it asked
     * have given up. Either way [requestRemoveAds] resolves with whatever is
     * ready, or the grace grant, so the tap always ends in a definite outcome.
     * A creative that lands after the timeout is kept for the next tap until
     * it expires.
     */
    suspend fun requestRemoveAdsWhenReady(
        activity: Any,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        withTimeoutOrNull(READY_TIMEOUT_MS) {
            val rewardedLoaded = awaitCreative(
                load = rewardedAdManager::load,
                isReady = rewardedAdManager.isReady,
                loadFailed = rewardedAdManager.loadFailed,
            )
            if (!rewardedLoaded) {
                Napier.d(tag = TAG, message = "rewarded load failed; loading the fallback format")
                awaitCreative(
                    load = rewardedInterstitialAdManager::load,
                    isReady = rewardedInterstitialAdManager.isReady,
                    loadFailed = rewardedInterstitialAdManager.loadFailed,
                )
            }
        }
        requestRemoveAds(activity, onGranted, onDeclined)
    }

    /**
     * Ask one format for a creative, then wait until it holds one (true) or
     * its request has given up (false). A creative already held and still
     * fresh answers at once, without a request.
     */
    private suspend fun awaitCreative(
        load: () -> Unit,
        isReady: StateFlow<Boolean>,
        loadFailed: StateFlow<Boolean>,
    ): Boolean {
        load()
        return combine(isReady, loadFailed) { ready, failed ->
            when {
                ready -> true
                failed -> false
                else -> null
            }
        }.filterNotNull().first()
    }

    /**
     * Run the chain. Exactly one of the callbacks fires, and only once:
     * - [onGranted] with the suppression duration and whether it was earned or
     *   granted as grace — an ad was completed, or nothing could be shown.
     * - [onDeclined] — the user dismissed a rewarded format without earning
     *   the reward, and no late reward followed within [LATE_REWARD_WAIT_MS].
     *
     * Either may run on a background thread: the Android ad SDK delivers its
     * callbacks there.
     */
    fun requestRemoveAds(
        activity: Any,
        onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        onDeclined: () -> Unit,
    ) {
        tryRewarded(activity, ChainRun(onGranted, onDeclined))
    }

    private fun tryRewarded(activity: Any, run: ChainRun) {
        if (!rewardedAdManager.isReady.value) {
            fallback(FORMAT_REWARDED, REASON_NOT_READY)
            tryRewardedInterstitial(activity, run)
            return
        }
        rewardedAdManager.showAd(
            activity = activity,
            onRewarded = { durationMs ->
                grant(FORMAT_REWARDED, REASON_EARNED, durationMs, RemoveAdsGrant.EARNED, run)
            },
            onDismissed = { decline(FORMAT_REWARDED, run) },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "rewarded show failed: $reason")
                // A run that already resolved must not go on to show another ad.
                if (!run.isResolved) {
                    fallback(FORMAT_REWARDED, REASON_SHOW_FAILED)
                    tryRewardedInterstitial(activity, run)
                }
            },
        )
    }

    private fun tryRewardedInterstitial(activity: Any, run: ChainRun) {
        if (!rewardedInterstitialAdManager.isReady.value) {
            fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_NOT_READY)
            grant(
                SOURCE_GRACE,
                REASON_NO_AD_AVAILABLE,
                GRACE_DURATION_MS,
                RemoveAdsGrant.GRACE,
                run,
            )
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
                    run,
                )
            },
            onDismissed = { decline(FORMAT_REWARDED_INTERSTITIAL, run) },
            onFailed = { reason ->
                Napier.w(tag = TAG, message = "rewarded interstitial show failed: $reason")
                if (!run.isResolved) {
                    fallback(FORMAT_REWARDED_INTERSTITIAL, REASON_SHOW_FAILED)
                    grant(
                        SOURCE_GRACE,
                        REASON_SHOW_FAILED,
                        GRACE_DURATION_MS,
                        RemoveAdsGrant.GRACE,
                        run,
                    )
                }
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
        run: ChainRun,
    ) {
        if (!run.resolve()) {
            Napier.w(tag = TAG, message = "grant ignored, run already resolved: source=$source")
            return
        }
        Napier.d(
            tag = TAG,
            message = "granted: source=$source reason=$reason durationMs=$durationMs kind=$kind",
        )
        analytics.log(AnalyticsEvent.RemoveAdsGranted(source, reason))
        run.onGranted(durationMs, kind)
    }

    private fun decline(format: String, run: ChainRun) {
        if (!run.resolve()) {
            Napier.w(tag = TAG, message = "decline ignored, run already resolved: format=$format")
            return
        }
        Napier.d(tag = TAG, message = "declined: format=$format")
        analytics.log(AnalyticsEvent.RemoveAdsDeclined(format))
        run.onDeclined()
    }

    /**
     * One run of the chain and its single terminal callback. The managers
     * settle each show once already ([RewardedShowOutcome]); this keeps the
     * promise [requestRemoveAds] makes on its own, so no stray stage callback
     * can log a second `remove_ads_granted` / `remove_ads_declined`, call the
     * caller back twice, or move a resolved run on to the next stage.
     */
    private class ChainRun(
        val onGranted: (durationMs: Long, grant: RemoveAdsGrant) -> Unit,
        val onDeclined: () -> Unit,
    ) {
        private val resolved = MutableStateFlow(false)

        val isResolved: Boolean get() = resolved.value

        /** True for exactly one caller: the one that resolves the run. */
        fun resolve(): Boolean = resolved.compareAndSet(expect = false, update = true)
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

/**
 * Settles one rewarded show into exactly one outcome — rewarded, declined or
 * failed — for the platform managers to report through their callbacks.
 *
 * The reward and the dismissal are separate callbacks, the next-gen Android SDK
 * delivers both on background threads, and a mediated adapter may report the
 * reward after the ad has closed (see [LATE_REWARD_WAIT_MS]). Treating every
 * rewardless dismissal as a decline logged a decline and then a grant for one
 * show. So a dismissal waits before it declines: a reward inside the wait
 * still wins, and one after it is dropped, because the decline is already out.
 *
 * Thread-safe: every outcome goes through one compare-and-set.
 */
internal class RewardedShowOutcome(
    private val scope: CoroutineScope,
    private val onRewarded: () -> Unit,
    private val onDeclined: () -> Unit,
    private val onFailed: (reason: String) -> Unit,
) {
    private val settled = MutableStateFlow(false)

    /** The user earned the reward. False when the show had already settled. */
    fun rewarded(): Boolean = settle(onRewarded)

    /** The ad closed. Declines unless the reward arrives within the wait. */
    fun dismissed() {
        if (settled.value) return
        scope.launch {
            delay(LATE_REWARD_WAIT_MS)
            settle(onDeclined)
        }
    }

    /** The ad could not be shown at all. */
    fun failed(reason: String) {
        settle { onFailed(reason) }
    }

    private fun settle(outcome: () -> Unit): Boolean {
        if (!settled.compareAndSet(expect = false, update = true)) return false
        outcome()
        return true
    }
}
