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
import pl.cuyer.rusthub.ui.ads.iosRewardedAdUnitId
import pl.cuyer.rusthub.ui.ads.IosAdsBridge

private const val TAG = "ads_diag_rewarded_ios"

/** Retry ceiling for a failed rewarded load; delays are 4s, 8s, 16s, 32s. */
private const val MAX_LOAD_RETRIES = 4

/** First retry waits this long; each further attempt doubles it. */
private const val RETRY_BASE_DELAY_MS: Long = 4_000L

/**
 * iOS rewarded-ad manager backed by the host's GMA SDK through
 * [IosAdsBridge]. `activity` is ignored — the host presents from the key
 * window's root view controller.
 *
 * Logs the same `rewarded_ad_*` events as the Android manager, at the same
 * moments. It used to log none, so iOS had no rewarded load, fill or show
 * counts at all — only the chain's `remove_ads_*` outcomes.
 */
actual class RewardedAdManager(
    private val analytics: AppAnalytics,
) {

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    actual val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    // GMA wants its load calls on the main thread, and the retry timer has to
    // hand back to it too.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Guards against overlapping loads. Without it every caller that warmed the
     * chain — the banner slot's view model and Settings both do — fired its own
     * concurrent request for the same unit.
     */
    private var isLoading = false

    actual fun startPreloading() {
        _loadFailed.value = false
        load(attempt = 0)
    }

    /**
     * Loads, and retries a failure with backoff.
     *
     * A single failed load used to leave `isReady` false for the rest of the
     * session with nothing ever trying again. That is what made the "remove
     * ads" button appear to grant a window for free: with rewarded permanently
     * not ready — and the interstitial formats being iOS stubs that are never
     * ready — [RemoveAdsAdChain] fell straight through to its grace grant
     * without presenting anything at all.
     */
    private fun load(attempt: Int) {
        if (_isReady.value || isLoading) return
        val loadRewarded = IosAdsBridge.loadRewarded ?: return
        isLoading = true
        loadRewarded(iosRewardedAdUnitId) { ok, error ->
            isLoading = false
            _isReady.value = ok
            if (ok) {
                Napier.d(tag = TAG) { "Rewarded ready" }
                analytics.log(AnalyticsEvent.RewardedAdLoaded)
                return@loadRewarded
            }
            // Once per failed request, retries included: on Android every
            // request is its own load call and logs its own failure too.
            val reason = error ?: "unknown"
            Napier.w(tag = TAG) { "Rewarded load failed (attempt $attempt): $reason" }
            analytics.log(AnalyticsEvent.RewardedAdFailedToLoad(reason))
            if (attempt >= MAX_LOAD_RETRIES) {
                Napier.w(tag = TAG) { "Rewarded retries exhausted; chain will fall back to grace" }
                _loadFailed.value = true
                return@loadRewarded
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
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        val show = IosAdsBridge.showRewarded
        if (show == null) {
            onFailed("No rewarded bridge registered")
            return
        }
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
            {
                _isReady.value = false
                startPreloading()
                outcome.dismissed()
            },
            { reason ->
                _isReady.value = false
                startPreloading()
                outcome.failed(reason)
            },
        )
    }

    actual companion object {
        actual val AD_FREE_DURATION_MS: Long = 24 * 60 * 60 * 1000L // 24 hours
    }
}
