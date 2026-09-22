package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages the rewarded interstitial ad used as the fallback of the remove-ads
 * chain when the [RewardedAdManager] request fails. Mirrors
 * [RewardedAdManager]: it loads only when [RemoveAdsAdChain] asks, which is
 * only after the rewarded request has failed, and nothing reloads after a
 * show.
 */
expect class RewardedInterstitialAdManager {

    /**
     * Emits `true` while a loaded creative younger than
     * [FULL_SCREEN_AD_TTL_MS] is held and can be shown now.
     */
    val isReady: StateFlow<Boolean>

    /**
     * Emits `true` once a load attempt has given up (no fill, error) and
     * nothing is loading, so a caller waiting for [isReady] can stop waiting
     * and try the next format. Cleared when a new load starts.
     */
    val loadFailed: StateFlow<Boolean>

    /**
     * Request a creative. A no-op while one is held or a request is in
     * flight; a held creative past [FULL_SCREEN_AD_TTL_MS] is dropped first.
     */
    fun load()

    /**
     * Show the loaded ad over [activity].
     *
     * Exactly one callback fires per show:
     * - [onRewarded] with the suppression duration in ms when the user earns the
     *   reward, including a reward reported up to [LATE_REWARD_WAIT_MS] after the
     *   ad closed (mediated adapters report in their own order).
     * - [onDismissed] when the ad closed and no reward arrived within that wait.
     * - [onFailed] if the ad cannot be shown (no ad ready, creative expired,
     *   SDK error, or a platform without the format).
     */
    fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    )
}
