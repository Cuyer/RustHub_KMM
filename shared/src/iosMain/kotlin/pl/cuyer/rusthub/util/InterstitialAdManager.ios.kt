package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** iOS stub — interstitial ads are not implemented on iOS yet. */
actual class InterstitialAdManager {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    actual fun startPreloading() = Unit

    actual fun showAd(
        activity: Any,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        onFailed("Interstitial ads not supported on iOS yet")
    }
}
