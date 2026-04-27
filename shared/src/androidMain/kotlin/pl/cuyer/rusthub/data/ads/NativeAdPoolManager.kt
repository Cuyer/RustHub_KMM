package pl.cuyer.rusthub.data.ads

import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import io.github.aakira.napier.Napier
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdActiveSlot
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder
import pl.cuyer.rusthub.util.MonetizationAnalytics
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pools native ads loaded with the GMA Next-Gen SDK.
 *
 * The next-gen migration replaces the old `AdLoader` + `AdRequest` flow with
 * [NativeAdLoader.load], a [NativeAdRequest] that carries the ad unit ID and
 * the desired [NativeAd.NativeAdType] list, plus a [NativeAdLoaderCallback].
 *
 * References:
 *  - https://developers.google.com/admob/android/next-gen/native
 *  - https://developers.google.com/admob/android/next-gen/migration/migrate-native
 *  - https://developers.google.com/admob/android/next-gen/migration/migrate-ad-requests
 */
class NativeAdPoolManager(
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

            // Pool was empty — load a fresh batch.
            pool.isLoading = true
            pool.publish(placement)
            val loaded = loadAdsBatch(
                placement = placement,
                count = placement.policy().targetPoolSize,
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
        )
        pool.isLoading = false
        if (loaded.isEmpty()) {
            if (pool.activeSlots.isEmpty()) {
                Napier.d(
                    tag = TAG,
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

    /**
     * Loads [count] ads in parallel using individual [NativeAdLoader.load] calls.
     *
     * AdMob documentation recommends loading one ad at a time when using
     * mediation (multi-ad requests are not supported with mediation), so we
     * fan out [count] independent next-gen requests instead.
     */
    private suspend fun loadAdsBatch(
        placement: AdPlacement,
        count: Int,
    ): List<PooledNativeAd> {
        if (count <= 0) return emptyList()
        val policy = placement.policy()
        val results = (0 until count).map {
            scope.async {
                loadSingleAd(
                    placement = placement,
                    adUnitId = placement.resolveAdUnitId(),
                    startMuted = policy.startMuted,
                )
            }
        }.awaitAll()
        return results.filterNotNull()
    }

    /**
     * Loads a single native ad via the GMA Next-Gen [NativeAdLoader].
     *
     * The next-gen SDK builds the request with a [NativeAdRequest.Builder]
     * that takes both the ad unit ID and the list of [NativeAd.NativeAdType]
     * formats up front. Video options also moved onto the request builder.
     */
    private suspend fun loadSingleAd(
        placement: AdPlacement,
        adUnitId: String,
        startMuted: Boolean,
    ): PooledNativeAd? {
        if (adUnitId.isBlank()) return null

        val adTypes = listOf(NativeAd.NativeAdType.NATIVE)
        val request = NativeAdRequest.Builder(adUnitId, adTypes)
            .setVideoOptions(
                VideoOptions.Builder()
                    .setStartMuted(startMuted)
                    .build(),
            )
            .build()

        return withTimeoutOrNull(LOAD_AD_TIMEOUT_MS.milliseconds) {
            suspendCancellableCoroutine { cont ->
                val callback = object : NativeAdLoaderCallback {
                    override fun onNativeAdLoaded(nativeAd: NativeAd) {
                        // Wire impression-level revenue + click/impression analytics.
                        nativeAd.adEventCallback = object : NativeAdEventCallback {
                            override fun onAdClicked() {
                                monetizationAnalytics.logAdClick(placement)
                            }

                            override fun onAdImpression() {
                                monetizationAnalytics.logAdImpression(placement)
                            }

                            override fun onAdPaid(adValue: AdValue) {
                                monetizationAnalytics.logAdPaid(
                                    placement = placement,
                                    valueMicros = adValue.valueMicros,
                                    currencyCode = adValue.currencyCode,
                                )
                            }
                        }

                        if (cont.isActive) {
                            cont.resume(
                                PooledNativeAd(
                                    id = UUID.randomUUID().toString(),
                                    ad = NativeAdWrapper(nativeAd),
                                    loadedAtMs = System.currentTimeMillis(),
                                ),
                            )
                        } else {
                            nativeAd.destroy()
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Napier.w(
                            tag = TAG,
                            message = "Failed to load native ad for ${placement.analyticsName}: $adError",
                        )
                        if (cont.isActive) cont.resume(null)
                    }
                }

                NativeAdLoader.load(request, callback)
            }
        }
    }

    private fun PlacementPool.publish(placement: AdPlacement) {
        val activeSlotsSnapshot: Map<String, NativeAdActiveSlot> = activeSlots
            .mapValues { (_, pooled) ->
                NativeAdActiveSlot(
                    ad = pooled.ad,
                    adId = pooled.id,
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
                maxAdsPerLoad = MAX_ADS_PER_LOAD,
                startMuted = true,
            )

            AdPlacement.SERVER_DETAILS,
            AdPlacement.ITEM_DETAILS,
            AdPlacement.MONUMENT_DETAILS -> PlacementPolicy(
                targetPoolSize = 1,
                maxAdsPerLoad = 1,
                startMuted = true,
            )
        }
    }

    private data class PlacementPolicy(
        val targetPoolSize: Int,
        val maxAdsPerLoad: Int,
        val startMuted: Boolean,
    )

    private data class PooledNativeAd(
        val id: String,
        val ad: NativeAdWrapper,
        val loadedAtMs: Long,
    )

    private class PlacementPool {
        val queue = ArrayDeque<PooledNativeAd>()
        val activeSlots = mutableMapOf<String, PooledNativeAd>()
        var isLoading: Boolean = false
        var hasFailed: Boolean = false
    }

    private companion object {
        const val TAG = "native_ads"
        const val MAX_ADS_PER_LOAD = 5
        const val LOAD_AD_TIMEOUT_MS = 10_000L
    }
}
