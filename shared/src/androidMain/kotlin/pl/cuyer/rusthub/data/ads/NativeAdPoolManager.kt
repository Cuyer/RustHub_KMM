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
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_DETAIL_NATIVE_MAX_ADS_PER_LOAD
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_DETAIL_NATIVE_TARGET_POOL_SIZE
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_FEED_NATIVE_MAX_ADS_PER_LOAD
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_FEED_NATIVE_TARGET_POOL_SIZE
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_NATIVE_CACHE_TTL_MINUTES
import pl.cuyer.rusthub.domain.model.ads.MAX_DETAIL_NATIVE_TARGET_POOL_SIZE
import pl.cuyer.rusthub.domain.model.ads.MAX_FEED_NATIVE_TARGET_POOL_SIZE
import pl.cuyer.rusthub.domain.model.ads.MAX_NATIVE_CACHE_TTL_MINUTES
import pl.cuyer.rusthub.domain.model.ads.MIN_NATIVE_CACHE_TTL_MINUTES
import pl.cuyer.rusthub.domain.model.ads.NativeCachePolicy
import pl.cuyer.rusthub.domain.model.ads.NativeAdActiveSlot
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder
import pl.cuyer.rusthub.util.AdsSdkInitializer
import pl.cuyer.rusthub.util.MonetizationAnalytics
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.getAdRemotePolicy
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
    private val remoteConfig: RemoteConfig,
    private val adsSdkInitializer: AdsSdkInitializer,
) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val poolState = MutableStateFlow<Map<AdPlacement, NativeAdSlotState>>(emptyMap())
    val state: StateFlow<Map<AdPlacement, NativeAdSlotState>> = poolState.asStateFlow()

    private val pools = mutableMapOf<AdPlacement, PlacementPool>()

    suspend fun warmUp(
        placement: AdPlacement,
        forceRefresh: Boolean = false,
    ) {
        mutex.withLock {
            val policy = placement.policy()
            val pool = pools.getOrPut(placement) { PlacementPool() }
            if (forceRefresh) {
                pool.destroyAll()
            }
            pool.pruneExpired(policy)
            ensurePoolSizeLocked(placement, pool, policy)
            pool.publish(placement)
        }
    }

    suspend fun acquire(
        placement: AdPlacement,
        slotKey: String = PRIMARY_AD_SLOT,
        forceRefresh: Boolean = false,
    ) {
        mutex.withLock {
            val policy = placement.policy()
            val pool = pools.getOrPut(placement) { PlacementPool() }
            if (forceRefresh) {
                pool.destroyAll()
            }
            pool.pruneExpired(policy)

            val current = pool.activeSlots[slotKey]
            if (!forceRefresh && current != null && !current.isExpired(policy)) {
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
                if (candidate.isExpired(policy)) {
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
                count = policy.targetPoolSize.coerceAtMost(policy.maxAdsPerLoad),
                policy = policy,
            )
            pool.isLoading = false
            if (loaded.isEmpty()) {
                pool.hasFailed = true
                monetizationAnalytics.logAdLoadResult(placement, "failed")
            } else {
                pool.hasFailed = false
                pool.activeSlots[slotKey] = loaded.first()
                loaded.drop(1).forEach { pool.queue.addLast(it) }
                loaded.forEach { _ -> monetizationAnalytics.logAdLoadResult(placement, "loaded") }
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
            val policy = placement.policy()
            val pool = pools[placement] ?: return
            val active = pool.activeSlots[slotKey] ?: return
            if (active.id != adInstanceId) {
                return
            }

            pool.activeSlots.remove(slotKey)
            if (destroy || active.isExpired(policy)) {
                destroyPooledAd(active)
            } else {
                pool.queue.addLast(active)
                pool.trimQueue(policy.targetPoolSize)
            }
            pool.publish(placement)
            if (!destroy) {
                scope.launch { warmUp(placement) }
            }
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
        policy: PlacementPolicy,
    ) {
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
            policy = policy,
        )
        pool.isLoading = false
        if (loaded.isEmpty()) {
            pool.hasFailed = true
            if (pool.activeSlots.isEmpty()) {
                Napier.d(
                    tag = TAG,
                    message = "Warm-up failed for ${placement.analyticsName}; publishing terminal failure",
                )
            }
            monetizationAnalytics.logAdLoadResult(placement, "failed")
            pool.publish(placement)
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
        policy: PlacementPolicy,
    ): List<PooledNativeAd> {
        if (count <= 0) return emptyList()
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
        // MobileAds.initialize must complete before any ad request is made.
        // This suspends (cheaply) if the SDK is still warming up and returns
        // immediately on all subsequent calls once initialization has finished.
        adsSdkInitializer.awaitReady()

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

    private fun PlacementPool.pruneExpired(policy: PlacementPolicy) {
        val iterator = queue.iterator()
        while (iterator.hasNext()) {
            val candidate = iterator.next()
            if (candidate.isExpired(policy)) {
                candidate.ad.destroy()
                iterator.remove()
            }
        }

        val expiredSlots = activeSlots.filterValues { it.isExpired(policy) }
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

    private fun PooledNativeAd.isExpired(policy: PlacementPolicy): Boolean {
        return System.currentTimeMillis() - loadedAtMs > policy.cacheTtlMs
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
        val remotePolicy = remoteConfig.getAdRemotePolicy()
        return when (this) {
            AdPlacement.SERVER_LIST,
            AdPlacement.ITEM_LIST,
            AdPlacement.MONUMENT_LIST -> remotePolicy.feed.native.toPlacementPolicy(
                defaultPoolSize = DEFAULT_FEED_NATIVE_TARGET_POOL_SIZE,
                defaultMaxAdsPerLoad = DEFAULT_FEED_NATIVE_MAX_ADS_PER_LOAD,
                maxPoolSize = MAX_FEED_NATIVE_TARGET_POOL_SIZE,
            )

            AdPlacement.SERVER_DETAILS,
            AdPlacement.ITEM_DETAILS,
            AdPlacement.MONUMENT_DETAILS -> remotePolicy.detail.native.toPlacementPolicy(
                defaultPoolSize = DEFAULT_DETAIL_NATIVE_TARGET_POOL_SIZE,
                defaultMaxAdsPerLoad = DEFAULT_DETAIL_NATIVE_MAX_ADS_PER_LOAD,
                maxPoolSize = MAX_DETAIL_NATIVE_TARGET_POOL_SIZE,
            )
        }
    }

    private fun NativeCachePolicy.toPlacementPolicy(
        defaultPoolSize: Int,
        defaultMaxAdsPerLoad: Int,
        maxPoolSize: Int,
    ): PlacementPolicy {
        val targetPoolSize = positiveOrDefault(targetPoolSize, defaultPoolSize)
            .coerceIn(1, maxPoolSize)
        val maxAdsPerLoad = positiveOrDefault(maxAdsPerLoad, defaultMaxAdsPerLoad)
            .coerceIn(1, maxPoolSize)
        val cacheTtlMs = (if (cacheTtlMinutes <= 0L) {
            DEFAULT_NATIVE_CACHE_TTL_MINUTES
        } else {
            cacheTtlMinutes
        })
            .coerceIn(MIN_NATIVE_CACHE_TTL_MINUTES, MAX_NATIVE_CACHE_TTL_MINUTES)
            .let { it * 60 * 1000L }
        return PlacementPolicy(
            targetPoolSize = targetPoolSize,
            maxAdsPerLoad = maxAdsPerLoad,
            cacheTtlMs = cacheTtlMs,
            startMuted = startMuted,
        )
    }

    private fun positiveOrDefault(value: Int, defaultValue: Int): Int {
        return if (value <= 0) defaultValue else value
    }

    private data class PlacementPolicy(
        val targetPoolSize: Int,
        val maxAdsPerLoad: Int,
        val cacheTtlMs: Long,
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
        const val LOAD_AD_TIMEOUT_MS = 10_000L
    }
}
