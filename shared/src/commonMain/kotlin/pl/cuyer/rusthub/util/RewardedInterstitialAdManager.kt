package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages a single rewarded interstitial ad used as the first fallback of the
 * remove-ads chain when no [RewardedAdManager] ad is available. Mirrors
 * [RewardedAdManager]: implementations pre-load the next ad after each show
 * cycle so a fresh creative is almost always ready.
 */
expect class RewardedInterstitialAdManager {

    /** Emits `true` when a loaded ad is ready to be shown immediately. */
    val isReady: StateFlow<Boolean>

    /**
     * Begin pre-loading. Safe to call multiple times; subsequent calls are
     * no-ops if loading has already started.
     */
    fun startPreloading()

    /**
     * Show the pre-loaded ad over [activity].
     *
     * - [onRewarded] is called with the suppression duration in ms when the
     *   user earns the reward; always fires before [onDismissed].
     * - [onDismissed] fires when the ad closes without a reward.
     * - [onFailed] fires if the ad cannot be shown (no ad ready, SDK error).
     */
    fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    )
}
