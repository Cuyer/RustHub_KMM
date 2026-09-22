package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages the rewarded ad that users can watch to suppress all ads
 * temporarily.
 *
 * Loads only when asked, and only [RemoveAdsAdChain] asks, once the user has
 * tapped to watch. Nothing is preloaded and nothing reloads after a show: a
 * creative that loads with no show waiting for it counts against the unit's
 * show rate, and it expires unseen an hour later.
 *
 * [AD_FREE_DURATION_MS] controls how long the suppression window lasts after
 * the user earns the reward.
 */
expect class RewardedAdManager {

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
     * Request a creative for the tap in progress. A no-op while one is held
     * or a request is in flight, so racing taps share one request; a held
     * creative past [FULL_SCREEN_AD_TTL_MS] is dropped first. One request per
     * call, never retried: a no-fill usually still is one seconds later. The
     * Android implementation awaits [AdsSdkInitializer.awaitReady] before
     * requesting.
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
     *   SDK error).
     *
     * Nothing loads after the ad closes: the next tap requests its own.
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
