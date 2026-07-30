package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages a single interstitial ad used as the last ad-backed fallback of the
 * remove-ads chain. Interstitials carry no reward callback, so the chain
 * treats a completed show-and-dismiss cycle as the user having "paid" for the
 * ad-free window.
 */
expect class InterstitialAdManager {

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
     * - [onDismissed] fires when the user closes the ad after it was shown.
     * - [onFailed] fires if the ad cannot be shown (no ad ready, SDK error).
     */
    fun showAd(
        activity: Any,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    )
}
