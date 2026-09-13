package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** iOS stub — rewarded interstitial ads are not implemented on iOS yet. */
actual class RewardedInterstitialAdManager {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    // A stub never loads, so anyone waiting on it should stop at once.
    actual val loadFailed: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()

    actual fun startPreloading() = Unit

    actual fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        onFailed("Rewarded interstitial ads not supported on iOS yet")
    }
}
