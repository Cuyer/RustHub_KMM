package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages the single interstitial of the `AdPlacement.FARMING_RESULT`
 * placement. [FarmingInterstitialController] loads it when a finished
 * calculation makes the next exit from Farming a chance to show one, and
 * shows it at that exit; nothing reloads after a show.
 */
expect class InterstitialAdManager {

    /**
     * Emits `true` while a loaded creative younger than
     * [FULL_SCREEN_AD_TTL_MS] is held and can be shown now.
     */
    val isReady: StateFlow<Boolean>

    /**
     * Begin loading. Safe to call multiple times: a no-op while a creative is
     * held or a request is in flight. A held creative past
     * [FULL_SCREEN_AD_TTL_MS] is dropped first, so the next call after the
     * deadline loads a fresh one.
     */
    fun startPreloading()

    /**
     * Show the pre-loaded ad over [activity].
     *
     * - [onDismissed] fires when the user closes the ad after it was shown.
     * - [onFailed] fires if the ad cannot be shown (no ad ready, creative
     *   expired, SDK error).
     */
    fun showAd(
        activity: Any,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    )
}
