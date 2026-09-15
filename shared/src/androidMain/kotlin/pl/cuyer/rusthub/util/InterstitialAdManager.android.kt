package pl.cuyer.rusthub.util

import android.app.Activity
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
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

private const val TAG = "ads_diag_interstitial"

actual class InterstitialAdManager(
    private val adsSdkInitializer: AdsSdkInitializer,
    private val analytics: AppAnalytics,
) {
    private val adUnitId: String
        get() = AndroidEnvironmentConfigHolder.requireConfig().interstitialAdUnitId

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isReady = MutableStateFlow(false)
    actual val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var currentAd: InterstitialAd? = null

    /**
     * Compare-and-set so two callers racing into [startPreloading] start one
     * load. Released again when a load fails: pacing between shows comes from
     * the AdMob unit's own 10-minute frequency cap, which answers a capped
     * request with no fill, and a flag that stayed set would turn that one
     * no-fill into "no interstitial for the rest of the session".
     */
    private val loadStarted = MutableStateFlow(false)

    actual fun startPreloading() {
        if (adUnitId.isBlank()) {
            Napier.w(tag = TAG, message = "interstitialAdUnitId is blank — skipping preload")
            return
        }
        if (!loadStarted.compareAndSet(expect = false, update = true)) return
        scope.launch {
            adsSdkInitializer.awaitReady()
            loadNextAd()
        }
    }

    actual fun showAd(
        activity: Any,
        onDismissed: () -> Unit,
        onFailed: (reason: String) -> Unit,
    ) {
        val ad = currentAd
        if (ad == null) {
            Napier.w(tag = TAG, message = "showAd called but no ad is ready")
            onFailed("No interstitial ad ready")
            return
        }

        // Claim the ad so concurrent calls don't reuse it, and release the load
        // flag so the next opportunity can ask for a fresh one.
        currentAd = null
        _isReady.value = false
        loadStarted.value = false

        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdPaid(value: AdValue) {
                analytics.logAdPaid(ad = ad, responseInfo = ad.getResponseInfo(), adFormat = AnalyticsEvent.AD_FORMAT_INTERSTITIAL, value = value)
            }

            override fun onAdShowedFullScreenContent() {
                Napier.d(tag = TAG, message = "onAdShowedFullScreenContent")
                analytics.log(AnalyticsEvent.InterstitialAdShown)
            }

            override fun onAdDismissedFullScreenContent() {
                Napier.d(tag = TAG, message = "onAdDismissedFullScreenContent")
                analytics.log(AnalyticsEvent.InterstitialAdDismissed)
                onDismissed()
                // Nothing reloads here. FarmingInterstitialController asks for
                // the next ad when a calculation makes a show possible; a request
                // straight after a show only meets the unit's 10-minute cap.
            }

            override fun onAdFailedToShowFullScreenContent(
                fullScreenContentError: FullScreenContentError,
            ) {
                Napier.w(
                    tag = TAG,
                    message = "onAdFailedToShowFullScreenContent: " +
                            fullScreenContentError.message,
                )
                onFailed(fullScreenContentError.message)
            }
        }

        ad.show(activity as Activity)
    }

    private fun loadNextAd() {
        if (adUnitId.isBlank()) return
        Napier.d(tag = TAG, message = "loadNextAd: adUnitId=$adUnitId")
        InterstitialAd.load(
            AdRequest.Builder(adUnitId).build(),
            object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Napier.d(tag = TAG, message = "onAdLoaded")
                    currentAd = ad
                    _isReady.value = true
                    analytics.log(AnalyticsEvent.InterstitialAdLoaded)
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Napier.w(tag = TAG, message = "onAdFailedToLoad: ${adError.message}")
                    currentAd = null
                    _isReady.value = false
                    loadStarted.value = false
                    analytics.log(AnalyticsEvent.InterstitialAdFailedToLoad(adError.message))
                }
            },
        )
    }
}
