package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.cuyer.rusthub.ui.ads.IOS_TEST_REWARDED_AD_UNIT_ID
import pl.cuyer.rusthub.ui.ads.IosAdsBridge

/**
 * iOS rewarded-ad manager backed by the host's GMA SDK through
 * [IosAdsBridge]. `activity` is ignored — the host presents from the key
 * window's root view controller.
 */
actual class RewardedAdManager {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    actual fun startPreloading() {
        if (_isReady.value) return
        val load = IosAdsBridge.loadRewarded ?: return
        load(IOS_TEST_REWARDED_AD_UNIT_ID) { ok, error ->
            if (!ok) Napier.w { "Rewarded load failed: $error" }
            _isReady.value = ok
        }
    }

    actual fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        val show = IosAdsBridge.showRewarded
        if (show == null) {
            onFailed("No rewarded bridge registered")
            return
        }
        var rewarded = false
        show(
            {
                rewarded = true
                onRewarded(AD_FREE_DURATION_MS)
            },
            {
                _isReady.value = false
                startPreloading()
                if (!rewarded) onDismissed()
            },
            { reason ->
                _isReady.value = false
                startPreloading()
                onFailed(reason)
            },
        )
    }

    actual companion object {
        actual val AD_FREE_DURATION_MS: Long = 3 * 24 * 60 * 60 * 1000L
    }
}
