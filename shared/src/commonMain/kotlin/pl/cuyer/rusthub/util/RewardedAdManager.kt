package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages a single rewarded ad that users can watch to suppress all ads
 * temporarily. Implementations pre-load the next ad after each show cycle so
 * a fresh creative is almost always ready.
 *
 * [AD_FREE_DURATION_MS] controls how long the suppression window lasts after
 * the user earns the reward.
 */
expect class RewardedAdManager {

    /** Emits `true` when a loaded ad is ready to be shown immediately. */
    val isReady: StateFlow<Boolean>

    /**
     * Emits `true` once a load attempt has given up (no fill, error, retries
     * exhausted) and nothing is loading, so a caller waiting for [isReady] can
     * stop waiting and try the next format. Cleared when a new load starts.
     */
    val loadFailed: StateFlow<Boolean>

    /**
     * Begin pre-loading. Safe to call multiple times; subsequent calls are
     * no-ops if loading has already started. Must be called after the GMA
     * SDK has been initialised (the Android implementation awaits
     * [AdsSdkInitializer.awaitReady] internally).
     */
    fun startPreloading()

    /**
     * Show the pre-loaded ad over [activity].
     *
     * Exactly one callback fires per show:
     * - [onRewarded] with the suppression duration in ms when the user earns the
     *   reward, including a reward reported up to [LATE_REWARD_WAIT_MS] after the
     *   ad closed (mediated adapters report in their own order).
     * - [onDismissed] when the ad closed and no reward arrived within that wait.
     * - [onFailed] if the ad cannot be shown (no ad ready, SDK error).
     *
     * After the ad closes a new load cycle starts automatically.
     */
    fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    )

    companion object {
        /**
         * Duration of the ad-free window granted after an ad was actually
         * served. A watched ad earns roughly one rewarded impression; the
         * window it buys has to suppress less inventory than that, or the
         * offer destroys more revenue than it makes. See
         * [RemoveAdsAdChain.GRACE_DURATION_MS] for the shorter window granted
         * when no ad could be shown at all.
         */
        val AD_FREE_DURATION_MS: Long
    }
}
