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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdActiveSlot
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT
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

    /** Aligned with AdMob recommendation (≤ 60 minutes). */
    private val adTtlMs = 50 * 60 * 1000L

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
        slotKey: String = PRIMARY_AD_SLOT,
        forceRefresh: Boolean = false,
    ) {
        mutex.withLock {
            val pool = pools.getOrPut(placement) { PlacementPool() }
            if (forceRefresh) {
                pool.destroyAll()
            }
            pool.pruneExpired()

            val current = pool.activeSlots[slotKey]
            if (!forceRefresh && current != null && !current.isExpired()) {
                pool.hasFailed = false
                pool.publish(placement)
                return
            }
            if (current != null) {
                destroyPooledAd(current)
                pool.activeSlots.remove(slotKey)
            }

            // Take from the queue if there's anything fresh available.
            while (pool.queue.isNotEmpty()) {
                val candidate = pool.queue.removeFirst()
                if (candidate.isExpired()) {
                    destroyPooledAd(candidate)
                    continue
                }
                pool.activeSlots[slotKey] = candidate
                pool.hasFailed = false
                pool.publish(placement)
                scope.launch { warmUp(placement) }
                return
            }

            // Pool was empty — kick off a fresh batch.
            pool.isLoading = true
            pool.publish(placement)
            val loaded = loadAdsBatch(
                placement = placement,
                count = placement.policy().targetPoolSize,
                retryOnVideoMismatch = true,
            )
            pool.isLoading = false
            if (loaded.isEmpty()) {
                pool.hasFailed = true
                monetizationAnalytics.logAdLoadResult(placement, "failed")
            } else {
                pool.hasFailed = false
                pool.activeSlots[slotKey] = loaded.first()
                loaded.drop(1).forEach { pool.queue.addLast(it) }
                loaded.forEach { monetizationAnalytics.logAdLoadResult(placement, "loaded") }
            }
            pool.publish(placement)
        }
    }

    suspend fun release(
        placement: AdPlacement,
        slotKey: String = PRIMARY_AD_SLOT,
        adInstanceId: String?,
        destroy: Boolean,
    ) {
        mutex.withLock {
            val pool = pools[placement] ?: return
            val active = pool.activeSlots[slotKey] ?: return
            if (active.id != adInstanceId) {
                return
            }

            pool.activeSlots.remove(slotKey)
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
        val activeCount = pool.activeSlots.size
        val desiredQueued = (policy.targetPoolSize - activeCount).coerceAtLeast(0)
        if (pool.queue.size >= desiredQueued || pool.isLoading) {
            return
        }

        val missing = (desiredQueued - pool.queue.size)
            .coerceAtMost(policy.maxAdsPerLoad)
        if (missing <= 0) return

        pool.isLoading = true
        pool.publish(placement)
        val loaded = loadAdsBatch(
            placement = placement,
            count = missing,
            retryOnVideoMismatch = true,
        )
        pool.isLoading = false
        if (loaded.isEmpty()) {
            if (pool.activeSlots.isEmpty()) {
                Napier.d(
                    tag = "native_ads",
                    message = "Warm-up degraded for ${placement.analyticsName}; keeping existing slot state",
                )
            }
            monetizationAnalytics.logAdLoadResult(placement, "failed")
            return
        }

        loaded.forEach { pool.queue.addLast(it) }
        pool.hasFailed = false
        loaded.forEach { monetizationAnalytics.logAdLoadResult(placement, "loaded") }
        pool.publish(placement)
    }

    private suspend fun loadAdsBatch(
        placement: AdPlacement,
        count: Int,
        retryOnVideoMismatch: Boolean,
    ): List<PooledNativeAd> {
        if (count <= 0) return emptyList()
        val policy = placement.policy()
        val rawLoaded = loadAds(
            placement = placement,
            adUnitId = placement.resolveAdUnitId(),
            count = count,
            startMuted = policy.startMuted,
        )
        if (rawLoaded.isEmpty()) return emptyList()

        if (policy.allowVideo) {
            return rawLoaded
        }

        // Video forbidden for this placement — drop video ads, retry once for a
        // top-up if needed.
        val (videoFree, videoBacked) = rawLoaded.partition { !it.containsVideo }
        videoBacked.forEach { destroyPooledAd(it) }
        if (videoFree.size >= count || !retryOnVideoMismatch) {
            return videoFree
        }
        val topUp = loadAdsBatch(
            placement = placement,
            count = count - videoFree.size,
            retryOnVideoMismatch = false,
        )
        return videoFree + topUp.filter { !it.containsVideo }
    }

    private suspend fun loadAds(
        placement: AdPlacement,
        adUnitId: String,
        count: Int,
        startMuted: Boolean,
    ): List<PooledNativeAd> = suspendCancellableCoroutine { cont ->
        if (adUnitId.isBlank()) {
            cont.resume(emptyList())
            return@suspendCancellableCoroutine
        }

        val collected = mutableListOf<PooledNativeAd>()
        var finished = false
        fun finish(result: List<PooledNativeAd>) {
            if (finished) return
            finished = true
            if (cont.isActive) cont.resume(result)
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
                    if (cont.isActive && !finished) {
                        collected += PooledNativeAd(
                            id = UUID.randomUUID().toString(),
                            ad = NativeAdWrapper(nativeAd),
                            loadedAtMs = System.currentTimeMillis(),
                            containsVideo = nativeAd.mediaContent?.hasVideoContent() == true,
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
                        finish(collected.toList())
                    }
                })
                // Generic native ad options shared with the AdLoader. The
                // builder API is named `withAdLoaderOptions` in some SDK
                // revisions and `withNativeAdOptions` in others — both target
                // `NativeAdOptions`.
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

            // Load up to [count] ads in a single AdLoader request — capped at
            // 5 by AdMob policy.
            adLoader.loadAds(AdRequest.Builder().build(), count.coerceAtMost(MAX_ADS_PER_LOAD_REQUEST))

            // The AdMob `loadAds(...)` API does not provide a single completion
            // callback. We poll the loader's `isLoading` flag and resume once
            // it goes false (or after the timeout), with whatever we collected.
            scope.launch {
                val deadline = System.currentTimeMillis() + LOAD_ADS_TIMEOUT_MS
                while (cont.isActive && !finished) {
                    delay(POLL_INTERVAL_MS)
                    if (!adLoader.isLoading) {
                        finish(collected.toList())
                        return@launch
                    }
                    if (System.currentTimeMillis() >= deadline) {
                        Napier.w(
                            tag = "native_ads",
                            message = "loadAds timeout for ${placement.analyticsName} " +
                                "(collected=${collected.size}/${count})",
                        )
                        finish(collected.toList())
                        return@launch
                    }
                }
            }
        }.onFailure { throwable ->
            Napier.w(
                tag = "native_ads",
                message = "Native ad loader threw for ${placement.analyticsName}: ${throwable.message}",
            )
            finish(collected.toList())
        }
    }

    private fun PlacementPool.publish(placement: AdPlacement) {
        val activeSlotsSnapshot: Map<String, NativeAdActiveSlot> = activeSlots
            .mapValues { (_, pooled) ->
                NativeAdActiveSlot(
                    ad = pooled.ad,
                    adId = pooled.id,
                    containsVideo = pooled.containsVideo,
                )
            }
        val primary = activeSlots[PRIMARY_AD_SLOT] ?: activeSlots.values.firstOrNull()
        poolState.update { current ->
            current + (
                placement to NativeAdSlotState(
                    activeAd = primary?.ad,
                    activeAdId = primary?.id,
                    availableCount = queue.size,
                    isLoading = isLoading,
                    hasFailed = hasFailed,
                    containsVideo = primary?.containsVideo == true,
                    slots = activeSlotsSnapshot,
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

        val expiredSlots = activeSlots.filterValues { it.isExpired() }
        for ((slotKey, expired) in expiredSlots) {
            expired.ad.destroy()
            activeSlots.remove(slotKey)
        }
    }

    private fun PlacementPool.trimQueue(maxSize: Int) {
        while (queue.size > maxSize) {
            destroyPooledAd(queue.removeFirst())
        }
    }

    private fun PlacementPool.destroyAll() {
        activeSlots.values.forEach { it.ad.destroy() }
        activeSlots.clear()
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
            AdPlacement.ITEM_DETAILS -> config.itemDetailsNativeAdUnitId
            AdPlacement.MONUMENT_DETAILS -> config.monumentDetailsNativeAdUnitId
        }
    }

    private fun AdPlacement.policy(): PlacementPolicy {
        return when (this) {
            AdPlacement.SERVER_LIST,
            AdPlacement.ITEM_LIST,
            AdPlacement.MONUMENT_LIST -> PlacementPolicy(
                targetPoolSize = 5,
                maxAdsPerLoad = MAX_ADS_PER_LOAD_REQUEST,
                allowVideo = false,
                startMuted = true,
            )

            AdPlacement.SERVER_DETAILS,
            AdPlacement.ITEM_DETAILS,
            AdPlacement.MONUMENT_DETAILS -> PlacementPolicy(
                targetPoolSize = 1,
                maxAdsPerLoad = 1,
                allowVideo = true,
                startMuted = true,
            )
        }
    }

    private data class PlacementPolicy(
        val targetPoolSize: Int,
        val maxAdsPerLoad: Int,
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
        val activeSlots = mutableMapOf<String, PooledNativeAd>()
        var isLoading: Boolean = false
        var hasFailed: Boolean = false
    }

    private companion object {
        const val MAX_ADS_PER_LOAD_REQUEST = 5
        const val POLL_INTERVAL_MS = 150L
        const val LOAD_ADS_TIMEOUT_MS = 12_000L
    }
}
