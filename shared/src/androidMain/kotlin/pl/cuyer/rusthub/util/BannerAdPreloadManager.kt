package pl.cuyer.rusthub.util

import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdPreloader
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import io.github.aakira.napier.Napier
import java.util.Collections

private const val TAG = "ads_diag_banner_preload"

/**
 * Thin wrapper over the GMA Next-Gen [BannerAdPreloader].
 *
 * Each distinct [preloadId] maintains its own buffer of ready-to-show banner
 * ads for a given ad unit + [AdSize]. [pollAd] hands back the next cached ad
 * (and the SDK refills the buffer in the background), so banner slots can render
 * with zero load latency. Preloading is only kicked off once the GMA SDK has
 * finished initializing.
 */
class BannerAdPreloadManager(
    private val adsSdkInitializer: AdsSdkInitializer,
) {
    private val startedPreloadIds = Collections.synchronizedSet(HashSet<String>())

    /**
     * Idempotently starts preloading for [preloadId]. Safe to call from
     * composition on every render — only the first call per id has any effect.
     */
    fun ensureStarted(preloadId: String, adUnitId: String, adSize: AdSize) {
        if (adUnitId.isBlank()) return
        if (!startedPreloadIds.add(preloadId)) return
        adsSdkInitializer.onReady {
            Napier.d(
                tag = TAG,
                message = "start preload: id=$preloadId, unit=$adUnitId, size=${adSize.width}x${adSize.height}",
            )
            val request = BannerAdRequest.Builder(adUnitId, adSize).build()
            // One ad in the buffer, not the SDK's default two. Whatever sits
            // in the buffer when the session ends was loaded and never shown,
            // and on a 31 s rotation a two-minute session showed four
            // creatives and wasted two; the SDK refills one slot well within
            // the 31 s the current creative stays up.
            BannerAdPreloader.start(
                preloadId,
                PreloadConfiguration(request, 1),
                object : PreloadCallback {
                    override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) {
                        Napier.d(tag = TAG, message = "onAdPreloaded: id=$preloadId")
                    }

                    override fun onAdsExhausted(preloadId: String) {
                        Napier.d(tag = TAG, message = "onAdsExhausted: id=$preloadId")
                    }

                    override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) {
                        Napier.w(
                            tag = TAG,
                            message = "onAdFailedToPreload: id=$preloadId, error=${adError.message}",
                        )
                    }
                },
            )
        }
    }

    /** Returns the next preloaded ad for [preloadId], or null if none is ready yet. */
    fun pollAd(preloadId: String): BannerAd? = BannerAdPreloader.pollAd(preloadId)
}
