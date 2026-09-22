package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.ui.ads.IosAdsBridge
import pl.cuyer.rusthub.ui.ads.iosInterstitialAdUnitId

private const val TAG = "ads_diag_interstitial_ios"

/**
 * iOS interstitial manager backed by the host's GMA SDK through
 * [IosAdsBridge]. `activity` is ignored — the host presents from the key
 * window's root view controller.
 *
 * Mirrors the Android manager: one ad is held at a time, one request per
 * [startPreloading], and nothing is queued when an ad leaves the screen. The
 * farming controller asks for the next one when a calculation makes a show
 * possible, and each such calculation is the next attempt after a no-fill.
 *
 * A failed load used to retry four times with backoff (4 s to 32 s). The
 * AdMob unit carries a 10-minute frequency cap, so the no-fill that follows a
 * show is the expected answer, and a retry inside that window could only be
 * refused again.
 */
actual class InterstitialAdManager(
    private val analytics: AppAnalytics,
) {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    // GMA wants its load calls on the main thread, and the expiry timer hands
    // back to it too.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val expiry = FullScreenAdExpiry(scope) { drop("expired") }

    /**
     * Guards against overlapping loads: every calculation that makes a show
     * possible asks for an ad.
     */
    private var isLoading = false

    /**
     * True between a successful present and its dismissal. Loading during that
     * window would hand the host a second ad to retain and drop the one
     * currently on screen — GMA holds the presenting ad weakly.
     */
    private var isPresenting = false

    actual fun startPreloading() {
        if (_isReady.value && expiry.isExpired()) drop("expired")
        if (_isReady.value || isLoading || isPresenting) return
        val loadInterstitial = IosAdsBridge.loadInterstitial ?: return
        isLoading = true
        loadInterstitial(iosInterstitialAdUnitId) { ok, error ->
            isLoading = false
            if (ok) {
                Napier.d(tag = TAG) { "Interstitial ready" }
                expiry.start()
                _isReady.value = true
                analytics.log(AnalyticsEvent.InterstitialAdLoaded)
                return@loadInterstitial
            }
            val reason = error ?: "unknown"
            Napier.w(tag = TAG) { "Interstitial load failed: $reason" }
            analytics.log(AnalyticsEvent.InterstitialAdFailedToLoad(reason))
        }
    }

    actual fun showAd(
        activity: Any,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        val show = IosAdsBridge.showInterstitial
        if (show == null) {
            onFailed("No interstitial bridge registered")
            return
        }
        if (!_isReady.value) {
            Napier.w(tag = TAG) { "showAd called but no ad is ready" }
            onFailed("No interstitial ad ready")
            return
        }
        if (expiry.isExpired()) {
            drop("expired")
            onFailed("Interstitial ad expired")
            return
        }
        // Claim the ad so a concurrent call doesn't try to present it twice.
        _isReady.value = false
        expiry.stop()
        isPresenting = true
        show(
            {
                Napier.d(tag = TAG) { "Interstitial shown" }
                analytics.log(AnalyticsEvent.InterstitialAdShown)
            },
            {
                isPresenting = false
                analytics.log(AnalyticsEvent.InterstitialAdDismissed)
                onDismissed()
            },
            { reason ->
                Napier.w(tag = TAG) { "Interstitial present failed: $reason" }
                isPresenting = false
                onFailed(reason)
            },
        )
    }

    /**
     * Forgets the held creative unshown. The host keeps its reference until the
     * next successful load replaces it, but nothing presents it once this side
     * says it is not ready.
     */
    private fun drop(reason: String) {
        if (!_isReady.value) return
        Napier.d(tag = TAG) { "Dropping the held interstitial: $reason" }
        _isReady.value = false
        expiry.stop()
    }
}
