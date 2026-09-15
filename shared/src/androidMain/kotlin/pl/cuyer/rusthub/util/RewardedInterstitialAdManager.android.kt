package pl.cuyer.rusthub.util

import android.app.Activity
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

private const val TAG = "ads_diag_rewarded_interstitial"

actual class RewardedInterstitialAdManager(
    private val adsSdkInitializer: AdsSdkInitializer,
    private val analytics: AppAnalytics,
) {
    private val adUnitId: String
        get() = AndroidEnvironmentConfigHolder.requireConfig().rewardedInterstitialAdUnitId

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    actual val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    private var currentAd: RewardedInterstitialAd? = null

    /** Compare-and-set so two callers racing into [startPreloading] start one load. */
    private val loadStarted = MutableStateFlow(false)

    actual fun startPreloading() {
        if (adUnitId.isBlank()) {
            Napier.w(tag = TAG, message = "rewardedInterstitialAdUnitId is blank — skipping preload")
            return
        }
        if (!loadStarted.compareAndSet(expect = false, update = true)) return
        _loadFailed.value = false
        scope.launch {
            adsSdkInitializer.awaitReady()
            loadNextAd()
        }
    }

    actual fun showAd(
        activity: Any,
        onRewarded: (durationMs: Long) -> Unit,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        val ad = currentAd
        if (ad == null) {
            Napier.w(tag = TAG, message = "showAd called but no ad is ready")
            onFailed("No rewarded interstitial ad ready")
            return
        }

        // Claim the ad so concurrent calls don't reuse it.
        currentAd = null
        _isReady.value = false

        // Exactly one of the three callbacks per show, settled the same way
        // as the rewarded format: the reward may arrive after the dismissal.
        val outcome = RewardedShowOutcome(
            scope = scope,
            onRewarded = {
                val durationMs = RewardedAdManager.AD_FREE_DURATION_MS
                analytics.log(AnalyticsEvent.RewardedInterstitialAdEarned(durationMs))
                onRewarded(durationMs)
            },
            onDeclined = {
                analytics.log(AnalyticsEvent.RewardedInterstitialAdDismissed)
                onDismissed()
            },
            onFailed = onFailed,
        )

        ad.adEventCallback = object : RewardedInterstitialAdEventCallback {
            override fun onAdPaid(value: AdValue) {
                analytics.logAdPaid(ad = ad, responseInfo = ad.getResponseInfo(), adFormat = AnalyticsEvent.AD_FORMAT_REWARDED_INTERSTITIAL, value = value)
            }

            override fun onAdShowedFullScreenContent() {
                Napier.d(tag = TAG, message = "onAdShowedFullScreenContent")
                analytics.log(AnalyticsEvent.RewardedInterstitialAdShown)
            }

            override fun onAdDismissedFullScreenContent() {
                Napier.d(tag = TAG, message = "onAdDismissedFullScreenContent")
                // Not a decline yet: that waits out a reward reported late.
                outcome.dismissed()
                // Always queue the next ad after the user closes the overlay.
                loadNextAd()
            }

            override fun onAdFailedToShowFullScreenContent(
                fullScreenContentError: FullScreenContentError,
            ) {
                Napier.w(
                    tag = TAG,
                    message = "onAdFailedToShowFullScreenContent: " +
                            fullScreenContentError.message,
                )
                outcome.failed(fullScreenContentError.message)
                loadNextAd()
            }
        }

        ad.show(
            activity as Activity,
        ) { rewardItem ->
            Napier.d(
                tag = TAG,
                message = "onUserEarnedReward: type=${rewardItem.type}, " +
                        "amount=${rewardItem.amount}, " +
                        "suppressionDurationMs=${RewardedAdManager.AD_FREE_DURATION_MS}",
            )
            if (!outcome.rewarded()) {
                Napier.w(tag = TAG, message = "reward arrived after the show settled; ignored")
            }
        }
    }

    private fun loadNextAd() {
        if (adUnitId.isBlank()) return
        Napier.d(tag = TAG, message = "loadNextAd: adUnitId=$adUnitId")
        RewardedInterstitialAd.load(
            AdRequest.Builder(adUnitId).build(),
            object : AdLoadCallback<RewardedInterstitialAd> {
                override fun onAdLoaded(ad: RewardedInterstitialAd) {
                    Napier.d(tag = TAG, message = "onAdLoaded")
                    currentAd = ad
                    _isReady.value = true
                    analytics.log(AnalyticsEvent.RewardedInterstitialAdLoaded)
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Napier.w(tag = TAG, message = "onAdFailedToLoad: ${adError.message}")
                    currentAd = null
                    _isReady.value = false
                    // Released so the next request can try again: loads are
                    // on demand now, and a guard that stayed set turned one
                    // no-fill into "no rewarded ad for the rest of the session".
                    loadStarted.value = false
                    _loadFailed.value = true
                    analytics.log(
                        AnalyticsEvent.RewardedInterstitialAdFailedToLoad(adError.message),
                    )
                }
            },
        )
    }
}
