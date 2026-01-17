package pl.cuyer.rusthub.data.ads

import android.annotation.SuppressLint
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository
import pl.cuyer.rusthub.util.ActivityProvider
import kotlin.coroutines.resume

@SuppressLint("MissingPermission")
class NativeAdRepositoryImpl(
    private val activityProvider: ActivityProvider
) : NativeAdRepository {

    private val adsState = MutableStateFlow<Map<String, NativeAdWrapper?>>(emptyMap())
    override val ads: Flow<Map<String, NativeAdWrapper?>> = adsState.asStateFlow()
    private val cachedAds = mutableMapOf<String, CachedAd>()
    private val adFreshnessMs = 30 * 60 * 1000L

    override suspend fun load(adId: String, forceRefresh: Boolean) {
        val cached = cachedAds[adId]
        if (!forceRefresh && cached != null) {
            val hasAd = cached.ad != null
            val isFresh = isFresh(cached.loadedAtMs)
            if (hasAd || isFresh) {
                return
            }
        }
        val ad = loadAd(adId)
        val now = System.currentTimeMillis()
        cachedAds[adId] = CachedAd(ad = ad, loadedAtMs = now)
        adsState.update { current -> current + (adId to ad) }
    }

    override suspend fun clear(adId: String) {
        adsState.update { current -> current - adId }
        cachedAds.remove(adId)
    }

    override fun clearAll() {
        cachedAds.values.forEach { cached ->
            cached.ad?.destroy()
        }
        cachedAds.clear()
        adsState.value = emptyMap()
    }

    private suspend fun loadAd(adId: String): NativeAd? = suspendCancellableCoroutine { cont ->
        val activity = activityProvider.currentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed || activity.window == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }

        val loader = AdLoader.Builder(activity, adId)
            .forNativeAd { ad ->
                if (!cont.isCompleted) cont.resume(ad)
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Napier.w(tag = "ads_state", message = "Failed to load ad: ${error.message}")
                    if (!cont.isCompleted) cont.resume(null)
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_LANDSCAPE)
                .build())
            .build()

        loader.loadAd(AdRequest.Builder().build())
        cont.invokeOnCancellation {
            // no-op
        }
    }

    private fun isFresh(loadedAtMs: Long): Boolean {
        return System.currentTimeMillis() - loadedAtMs < adFreshnessMs
    }

    private data class CachedAd(
        val ad: NativeAdWrapper?,
        val loadedAtMs: Long
    )
}
