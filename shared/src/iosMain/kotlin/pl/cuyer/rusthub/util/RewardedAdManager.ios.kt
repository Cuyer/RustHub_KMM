package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.ui.ads.iosRewardedAdUnitId
import pl.cuyer.rusthub.ui.ads.IosAdsBridge

private const val TAG = "ads_diag_rewarded_ios"

/**
 * iOS rewarded-ad manager backed by the host's GMA SDK through
 * [IosAdsBridge]. `activity` is ignored — the host presents from the key
 * window's root view controller.
 *
 * Logs the same `rewarded_ad_*` events as the Android manager, at the same
 * moments. It used to log none, so iOS had no rewarded load, fill or show
 * counts at all — only the chain's `remove_ads_*` outcomes.
 *
 * One request per [load], as on Android. A failed load used to retry four
 * times with backoff (4 s to 32 s); with loads only on a tap, the chain has
 * resolved within [RemoveAdsAdChain.READY_TIMEOUT_MS] and every retry after
 * that could only fill a creative nobody was waiting for.
 */
actual class RewardedAdManager(
    private val analytics: AppAnalytics,
) {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    actual val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    // GMA wants its load calls on the main thread, and the expiry timer hands
    // back to it too.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val expiry = FullScreenAdExpiry(scope) { drop("expired") }

    /**
     * Guards against overlapping loads: a second tap while a request is in
     * flight joins it rather than starting another.
     */
    private var isLoading = false

    actual fun load() {
        if (_isReady.value && expiry.isExpired()) drop("expired")
        if (_isReady.value || isLoading) return
        val loadRewarded = IosAdsBridge.loadRewarded
        if (loadRewarded == null) {
            Napier.w(tag = TAG) { "No rewarded bridge registered" }
            // Says so at once, so the chain moves on instead of waiting out its timeout.
            _loadFailed.value = true
            return
        }
        _loadFailed.value = false
        isLoading = true
        loadRewarded(iosRewardedAdUnitId) { ok, error ->
            isLoading = false
            if (ok) {
                Napier.d(tag = TAG) { "Rewarded ready" }
                expiry.start()
                _isReady.value = true
                analytics.log(AnalyticsEvent.RewardedAdLoaded)
                return@loadRewarded
            }
            val reason = error ?: "unknown"
            Napier.w(tag = TAG) { "Rewarded load failed: $reason" }
            analytics.log(AnalyticsEvent.RewardedAdFailedToLoad(reason))
            _loadFailed.value = true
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
        if (!_isReady.value) {
            Napier.w(tag = TAG) { "showAd called but no ad is ready" }
            onFailed("No rewarded ad ready")
            return
        }
        if (expiry.isExpired()) {
            drop("expired")
            onFailed("Rewarded ad expired")
            return
        }
        // Claim the ad; nothing loads behind this show, the next tap requests
        // its own.
        _isReady.value = false
        expiry.stop()
        // Exactly one of the three callbacks per show, settled the same way as
        // on Android rather than trusting the reward to beat the dismissal.
        val outcome = RewardedShowOutcome(
            scope = scope,
            onRewarded = {
                analytics.log(AnalyticsEvent.RewardedAdEarned(AD_FREE_DURATION_MS))
                onRewarded(AD_FREE_DURATION_MS)
            },
            onDeclined = {
                analytics.log(AnalyticsEvent.RewardedAdDismissed)
                onDismissed()
            },
            onFailed = onFailed,
        )
        show(
            {
                Napier.d(tag = TAG) { "Rewarded shown" }
                analytics.log(AnalyticsEvent.RewardedAdShown)
            },
            {
                if (!outcome.rewarded()) {
                    Napier.w(tag = TAG) { "Reward arrived after the show settled; ignored" }
                }
            },
            { outcome.dismissed() },
            { reason -> outcome.failed(reason) },
        )
    }

    /**
     * Forgets the held creative unshown. The host keeps its reference until the
     * next successful load replaces it, but nothing presents it once this side
     * says it is not ready.
     */
    private fun drop(reason: String) {
        if (!_isReady.value) return
        Napier.d(tag = TAG) { "Dropping the held rewarded ad: $reason" }
        _isReady.value = false
        expiry.stop()
    }

    actual companion object {
        actual val AD_FREE_DURATION_MS: Long = 24 * 60 * 60 * 1000L // 24 hours
    }
}
