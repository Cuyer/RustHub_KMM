package pl.cuyer.rusthub.data.ads

import android.content.Context
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import io.github.aakira.napier.Napier
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder
import pl.cuyer.rusthub.util.MonetizationAnalytics
import kotlin.coroutines.resume

class NativeAdPoolManager(
    private val context: Context,
    private val monetizationAnalytics: MonetizationAnalytics,
) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val poolState = MutableStateFlow<Map<AdPlacement, NativeAdSlotState>>(emptyMap())
    val state: StateFlow<Map<AdPlacement, NativeAdSlotState>> = poolState.asStateFlow()

    private val pools = mutableMapOf<AdPlacement, PlacementPool>()
    private val adTtlMs = 20 * 60 * 1000L

    suspend fun warmUp(
        placement: AdPlacement,
        forceRefresh: Boolean = false,
    ) {
        mutex.withLock {
            val pool = pools.getOrPut(placement) { PlacementPool() }
            if (forceRefresh) {
                pool.destroyAll()
            }
            pool.pruneExpired()
            ensurePoolSizeLocked(placement, pool)
            pool.publish(placement)
        }
    }

    suspend fun acquire(
        placement: AdPlacement,
        forceRefresh: Boolean = false,
    ) {
        mutex.withLock {
            val pool = pools.getOrPut(placement) { PlacementPool() }
            if (forceRefresh) {
                pool.destroyAll()
            }
            pool.pruneExpired()

            val currentActive = pool.active
            if (!forceRefresh && currentActive != null && !currentActive.isExpired()) {
                pool.hasFailed = false
                pool.publish(placement)
                return
            }
            if (currentActive != null) {
                destroyPooledAd(currentActive)
                pool.active = null
            }

            while (pool.queue.isNotEmpty()) {
                val candidate = pool.queue.removeFirst()
                if (candidate.isExpired()) {
                    destroyPooledAd(candidate)
                    continue
                }
                pool.active = candidate
                pool.hasFailed = false
                pool.publish(placement)
                scope.launch { warmUp(placement) }
                return
            }

            pool.isLoading = true
            pool.publish(placement)
            val loaded = loadPooledAd(placement, retryOnVideoMismatch = true)
            pool.isLoading = false
            if (loaded == null) {
                pool.active = null
                pool.hasFailed = true
                monetizationAnalytics.logAdLoadResult(placement, "failed")
            } else {
                pool.active = loaded
                pool.hasFailed = false
                monetizationAnalytics.logAdLoadResult(placement, "loaded")
                scope.launch { warmUp(placement) }
            }
            pool.publish(placement)
        }
    }

    suspend fun release(
        placement: AdPlacement,
        adInstanceId: String?,
        destroy: Boolean,
    ) {
        mutex.withLock {
            val pool = pools[placement] ?: return
            val active = pool.active ?: return
            if (active.id != adInstanceId) {
                return
            }

            pool.active = null
            if (destroy || active.isExpired()) {
                destroyPooledAd(active)
            } else {
                pool.queue.addLast(active)
                pool.trimQueue(placement.policy().targetPoolSize)
            }
            pool.publish(placement)
            if (!destroy) {
                scope.launch { warmUp(placement) }
            }
        }
    }

    suspend fun clear(placement: AdPlacement) {
        mutex.withLock {
            pools.remove(placement)?.destroyAll()
            poolState.update { current -> current - placement }
        }
    }

    fun clearAll() {
        pools.values.forEach { it.destroyAll() }
        pools.clear()
        poolState.value = emptyMap()
    }

    private suspend fun ensurePoolSizeLocked(
        placement: AdPlacement,
        pool: PlacementPool,
    ) {
        val policy = placement.policy()
        val desiredQueued = (policy.targetPoolSize - if (pool.active != null) 1 else 0).coerceAtLeast(0)
        if (pool.queue.size >= desiredQueued || pool.isLoading) {
            return
        }

        while (pool.queue.size < desiredQueued) {
            pool.isLoading = true
            pool.publish(placement)
            val loaded = loadPooledAd(placement, retryOnVideoMismatch = true)
            pool.isLoading = false
            if (loaded == null) {
                if (pool.active == null) {
                    Napier.d(
                        tag = "native_ads",
                        message = "Warm-up degraded for ${placement.analyticsName}; keeping existing slot state",
                    )
                }
                monetizationAnalytics.logAdLoadResult(placement, "failed")
                break
            }
            pool.queue.addLast(loaded)
            pool.hasFailed = false
            monetizationAnalytics.logAdLoadResult(placement, "loaded")
            pool.publish(placement)

            if (pool.queue.size > policy.warmThreshold) {
                break
            }
        }
    }

    private suspend fun loadPooledAd(
        placement: AdPlacement,
        retryOnVideoMismatch: Boolean,
    ): PooledNativeAd? {
        val policy = placement.policy()
        val loaded = loadAd(
            placement = placement,
            adUnitId = placement.resolveAdUnitId(),
            startMuted = policy.startMuted,
        ) ?: return null

        if (!policy.allowVideo && loaded.containsVideo) {
            destroyPooledAd(loaded)
            return if (retryOnVideoMismatch) {
                loadPooledAd(placement, retryOnVideoMismatch = false)
            } else {
                null
            }
        }
        return loaded
    }

    private suspend fun loadAd(
        placement: AdPlacement,
        adUnitId: String,
        startMuted: Boolean,
    ): PooledNativeAd? = suspendCancellableCoroutine { cont ->
        if (adUnitId.isBlank()) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }

        runCatching {
            val adLoader = AdLoader.Builder(context, adUnitId)
                .forNativeAd { nativeAd ->
                    nativeAd.setOnPaidEventListener { value: AdValue ->
                        monetizationAnalytics.logAdPaid(
                            placement = placement,
                            valueMicros = value.valueMicros,
                            currencyCode = value.currencyCode,
                        )
                    }

                    if (cont.isActive) {
                        cont.resume(
                            PooledNativeAd(
                                id = UUID.randomUUID().toString(),
                                ad = NativeAdWrapper(nativeAd),
                                loadedAtMs = System.currentTimeMillis(),
                                containsVideo = nativeAd.mediaContent?.hasVideoContent() == true,
                            ),
                        )
                    } else {
                        nativeAd.destroy()
                    }
                }
                .withAdListener(object : AdListener() {
                    override fun onAdClicked() {
                        monetizationAnalytics.logAdClick(placement)
                    }

                    override fun onAdImpression() {
                        monetizationAnalytics.logAdImpression(placement)
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Napier.w(
                            tag = "native_ads",
                            message = "Failed to load native ad for ${placement.analyticsName}: $adError",
                        )
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setVideoOptions(
                            VideoOptions.Builder()
                                .setStartMuted(startMuted)
                                .build(),
                        )
                        .build(),
                )
                .build()

            adLoader.loadAd(AdRequest.Builder().build())
        }.onFailure { throwable ->
            Napier.w(
                tag = "native_ads",
                message = "Native ad loader threw for ${placement.analyticsName}: ${throwable.message}",
            )
            if (cont.isActive) {
                cont.resume(null)
            }
        }
    }

    private fun PlacementPool.publish(placement: AdPlacement) {
        poolState.update { current ->
            current + (
                placement to NativeAdSlotState(
                    activeAd = active?.ad,
                    activeAdId = active?.id,
                    availableCount = queue.size,
                    isLoading = isLoading,
                    hasFailed = hasFailed,
                    containsVideo = active?.containsVideo == true,
                )
                )
        }
    }

    private fun PlacementPool.pruneExpired() {
        val iterator = queue.iterator()
        while (iterator.hasNext()) {
            val candidate = iterator.next()
            if (candidate.isExpired()) {
                candidate.ad.destroy()
                iterator.remove()
            }
        }

        if (active?.isExpired() == true) {
            active?.ad?.destroy()
            active = null
        }
    }

    private fun PlacementPool.trimQueue(maxSize: Int) {
        while (queue.size > maxSize) {
            destroyPooledAd(queue.removeFirst())
        }
    }

    private fun PlacementPool.destroyAll() {
        active?.ad?.destroy()
        active = null
        queue.forEach { it.ad.destroy() }
        queue.clear()
        isLoading = false
        hasFailed = false
    }

    private fun PooledNativeAd.isExpired(): Boolean {
        return System.currentTimeMillis() - loadedAtMs > adTtlMs
    }

    private fun destroyPooledAd(pooledAd: PooledNativeAd?) {
        pooledAd?.ad?.destroy()
    }

    private fun AdPlacement.resolveAdUnitId(): String {
        val config = AndroidEnvironmentConfigHolder.requireConfig()
        return when (this) {
            AdPlacement.SERVER_LIST -> config.serverListNativeAdUnitId
            AdPlacement.ITEM_LIST -> config.itemListNativeAdUnitId
            AdPlacement.MONUMENT_LIST -> config.monumentListNativeAdUnitId
            AdPlacement.SERVER_DETAILS -> config.serverDetailsNativeAdUnitId
        }
    }

    private fun AdPlacement.policy(): PlacementPolicy {
        return when (this) {
            AdPlacement.SERVER_LIST,
            AdPlacement.ITEM_LIST,
            AdPlacement.MONUMENT_LIST -> PlacementPolicy(
                targetPoolSize = 2,
                warmThreshold = 1,
                allowVideo = false,
                startMuted = true,
            )

            AdPlacement.SERVER_DETAILS -> PlacementPolicy(
                targetPoolSize = 1,
                warmThreshold = 0,
                allowVideo = true,
                startMuted = true,
            )
        }
    }

    private data class PlacementPolicy(
        val targetPoolSize: Int,
        val warmThreshold: Int,
        val allowVideo: Boolean,
        val startMuted: Boolean,
    )

    private data class PooledNativeAd(
        val id: String,
        val ad: NativeAdWrapper,
        val loadedAtMs: Long,
        val containsVideo: Boolean,
    )

    private class PlacementPool {
        val queue = ArrayDeque<PooledNativeAd>()
        var active: PooledNativeAd? = null
        var isLoading: Boolean = false
        var hasFailed: Boolean = false
    }
}
