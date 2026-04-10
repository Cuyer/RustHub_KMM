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
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder
import pl.cuyer.rusthub.util.MonetizationAnalytics
import pl.cuyer.rusthub.util.ActivityProvider
import kotlin.coroutines.resume

@SuppressLint("MissingPermission")
class NativeAdRepositoryImpl(
    private val activityProvider: ActivityProvider,
    private val monetizationAnalytics: MonetizationAnalytics,
) : NativeAdRepository {

    private val adsState = MutableStateFlow<Map<AdPlacement, NativeAdSlotState>>(emptyMap())
    override val ads: Flow<Map<AdPlacement, NativeAdSlotState>> = adsState.asStateFlow()
    private val cachedAds = mutableMapOf<AdPlacement, CachedAd>()
    private val adFreshnessMs = 30 * 60 * 1000L

    override suspend fun load(placement: AdPlacement, forceRefresh: Boolean) {
        val existingState = adsState.value[placement]
        if (!forceRefresh && existingState?.isLoading == true) {
            return
        }

        val cached = cachedAds[placement]
        if (!forceRefresh && cached != null && isFresh(cached.loadedAtMs)) {
            adsState.update { current ->
                current + (placement to NativeAdSlotState(ad = cached.ad))
            }
            return
        }

        if (!forceRefresh && existingState?.hasFailed == true) {
            return
        }

        adsState.update { current ->
            current + (placement to NativeAdSlotState(isLoading = true))
        }

        when (val result = loadAd(placement, resolveAdUnitId(placement))) {
            is LoadResult.Success -> {
                cachedAds[placement]?.ad?.takeIf { it !== result.ad }?.destroy()
                cachedAds[placement] = CachedAd(
                    ad = result.ad,
                    loadedAtMs = System.currentTimeMillis(),
                )
                adsState.update { current ->
                    current + (placement to NativeAdSlotState(ad = result.ad))
                }
                monetizationAnalytics.logAdLoadResult(placement, result = "loaded")
            }

            is LoadResult.Error -> {
                cachedAds.remove(placement)?.ad?.destroy()
                adsState.update { current ->
                    current + (placement to NativeAdSlotState(hasFailed = true))
                }
                monetizationAnalytics.logAdLoadResult(placement, result = "failed")
                Napier.w(tag = "ads_state", message = "Failed to load ad: ${result.message}")
            }

            LoadResult.Skipped -> {
                adsState.update { current -> current - placement }
            }
        }
    }

    override suspend fun clear(placement: AdPlacement) {
        adsState.update { current -> current - placement }
        cachedAds.remove(placement)?.ad?.destroy()
    }

    override fun clearAll() {
        cachedAds.values.forEach { cached ->
            cached.ad.destroy()
        }
        cachedAds.clear()
        adsState.value = emptyMap()
    }

    private suspend fun loadAd(
        placement: AdPlacement,
        adUnitId: String,
    ): LoadResult = suspendCancellableCoroutine { cont ->
        val activity = activityProvider.currentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed || activity.window == null) {
            cont.resume(LoadResult.Skipped)
            return@suspendCancellableCoroutine
        }

        val loader = AdLoader.Builder(activity, adUnitId)
            .forNativeAd { ad ->
                if (!cont.isCompleted) {
                    cont.resume(LoadResult.Success(ad))
                }
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!cont.isCompleted) {
                        cont.resume(LoadResult.Error(error.message))
                    }
                }

                override fun onAdImpression() {
                    monetizationAnalytics.logAdImpression(placement)
                }

                override fun onAdClicked() {
                    monetizationAnalytics.logAdClick(placement)
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_LANDSCAPE)
                    .build()
            )
            .build()

        loader.loadAd(AdRequest.Builder().build())
        cont.invokeOnCancellation {
            // no-op
        }
    }

    private fun resolveAdUnitId(placement: AdPlacement): String {
        val config = AndroidEnvironmentConfigHolder.requireConfig()
        return when (placement) {
            AdPlacement.SERVER_LIST -> config.serverListNativeAdUnitId
            AdPlacement.ITEM_LIST -> config.itemListNativeAdUnitId
            AdPlacement.MONUMENT_LIST -> config.monumentListNativeAdUnitId
        }
    }

    private fun isFresh(loadedAtMs: Long): Boolean {
        return System.currentTimeMillis() - loadedAtMs < adFreshnessMs
    }

    private data class CachedAd(
        val ad: NativeAdWrapper,
        val loadedAtMs: Long,
    )

    private sealed interface LoadResult {
        data class Success(val ad: NativeAdWrapper) : LoadResult
        data class Error(val message: String) : LoadResult
        data object Skipped : LoadResult
    }
}
