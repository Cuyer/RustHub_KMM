package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.ui.ads.IosAdsBridge
import pl.cuyer.rusthub.ui.ads.iosInterstitialAdUnitId

private const val TAG = "ads_diag_interstitial_ios"

/** Retry ceiling for a failed interstitial load; delays are 4s, 8s, 16s, 32s. */
private const val MAX_LOAD_RETRIES = 4

/** First retry waits this long; each further attempt doubles it. */
private const val RETRY_BASE_DELAY_MS: Long = 4_000L

/**
 * iOS interstitial manager backed by the host's GMA SDK through
 * [IosAdsBridge]. `activity` is ignored — the host presents from the key
 * window's root view controller.
 *
 * Mirrors [RewardedAdManager], including its retry ladder: one ad is held at a
 * time. Nothing is queued when an ad leaves the screen: the farming controller
 * asks for the next one when a calculation makes a show possible.
 *
 * The ladder is bounded on purpose. The AdMob unit carries a 10-minute
 * frequency cap, so the no-fill that follows a show is the expected answer,
 * not a fault — retrying past a minute of backoff would just spend requests
 * against a window that has not moved. Re-entering the ladder is instead left
 * to the next [startPreloading] call, which the callers make when a placement
 * finds nothing loaded.
 */
actual class InterstitialAdManager(
    private val analytics: AppAnalytics,
) {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    // GMA wants its load calls on the main thread, and the retry timer has to
    // hand back to it too.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Guards against overlapping loads: every screen that may show an
     * interstitial warms this manager, as does the remove-ads chain.
     */
    private var isLoading = false

    /**
     * True between a successful present and its dismissal. Loading during that
     * window would hand the host a second ad to retain and drop the one
     * currently on screen — GMA holds the presenting ad weakly.
     */
    private var isPresenting = false

    actual fun startPreloading() {
        load(attempt = 0)
    }

    private fun load(attempt: Int) {
        if (_isReady.value || isLoading || isPresenting) return
        val loadInterstitial = IosAdsBridge.loadInterstitial ?: return
        isLoading = true
        loadInterstitial(iosInterstitialAdUnitId) { ok, error ->
            isLoading = false
            _isReady.value = ok
            if (ok) {
                Napier.d(tag = TAG) { "Interstitial ready" }
                analytics.log(AnalyticsEvent.InterstitialAdLoaded)
                return@loadInterstitial
            }
            val reason = error ?: "unknown"
            Napier.w(tag = TAG) { "Interstitial load failed (attempt $attempt): $reason" }
            analytics.log(AnalyticsEvent.InterstitialAdFailedToLoad(reason))
            if (attempt >= MAX_LOAD_RETRIES) {
                Napier.w(tag = TAG) {
                    "Interstitial retries exhausted; waiting for the next warm-up"
                }
                return@loadInterstitial
            }
            val next = attempt + 1
            scope.launch {
                delay(RETRY_BASE_DELAY_MS shl attempt)
                load(next)
            }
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
        // Claim the ad so a concurrent call doesn't try to present it twice.
        _isReady.value = false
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
}
