package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_INLINE_AD_INTERVAL
import pl.cuyer.rusthub.domain.model.ads.DEFAULT_INLINE_AD_MAX_COUNT
import pl.cuyer.rusthub.domain.model.ads.MIN_INLINE_AD_ORGANIC_ITEMS
import pl.cuyer.rusthub.domain.model.ads.NativeAdActiveSlot
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.model.ads.inlineAdInsertIndices
import pl.cuyer.rusthub.domain.model.ads.shouldRenderInlineAdSlot
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ads.AcquireNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.ReleaseNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.WarmUpNativeAdsUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.getAdRemotePolicy

private const val INLINE_SLOT_KEY_PREFIX = "inline_"
private const val TAG = "ads_diag_vm"

class NativeAdPlacementViewModel(
    private val placement: AdPlacement,
    private val warmUpNativeAdsUseCase: WarmUpNativeAdsUseCase,
    private val acquireNativeAdUseCase: AcquireNativeAdUseCase,
    private val releaseNativeAdUseCase: ReleaseNativeAdUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
) : BaseViewModel() {
    private val adPolicy = remoteConfig.getAdRemotePolicy()

    private val adInsertAfter = adPolicy.feed.inline.insertAfter
        .coerceAtLeast(MIN_INLINE_AD_ORGANIC_ITEMS)

    private val adInterval = adPolicy.feed.inline.interval
        .let { if (it <= 0) DEFAULT_INLINE_AD_INTERVAL else it }
        .coerceAtLeast(MIN_INLINE_AD_ORGANIC_ITEMS)

    private val adMaxCount = adPolicy.feed.inline.maxCount
        .let { if (it <= 0) DEFAULT_INLINE_AD_MAX_COUNT else it }
        .coerceIn(1, DEFAULT_INLINE_AD_MAX_COUNT)

    private val placementEnabledKey = when (placement) {
        AdPlacement.SERVER_LIST -> RemoteConfigKeys.ADS_SERVER_LIST_ENABLED
        AdPlacement.ITEM_LIST -> RemoteConfigKeys.ADS_ITEM_LIST_ENABLED
        AdPlacement.MONUMENT_LIST -> RemoteConfigKeys.ADS_MONUMENT_LIST_ENABLED
        AdPlacement.SERVER_DETAILS -> RemoteConfigKeys.ADS_SERVER_DETAILS_ENABLED
        AdPlacement.ITEM_DETAILS -> RemoteConfigKeys.ADS_ITEM_DETAILS_ENABLED
        AdPlacement.MONUMENT_DETAILS -> RemoteConfigKeys.ADS_MONUMENT_DETAILS_ENABLED
    }

    private val inlineFeedSnapshot = MutableStateFlow(InlineFeedSnapshot())

    private val showAds = combine(
        getUserUseCase(),
        adsSessionCoordinator.state,
        adsEntitlementCoordinator.state,
    ) { user, eligibilityState, entitlementState ->
        val adsEnabled = remoteConfig.getBoolean(RemoteConfigKeys.FEATURE_ADS_ENABLED)
        val placementEnabled = remoteConfig.getBoolean(placementEnabledKey)
        val isSubscribed = user?.subscribed == true
        val result = canShowAds(
            cachedUserSubscribed = isSubscribed,
            placementEnabled = placementEnabled,
            adsEnabled = adsEnabled,
            eligibilityState = eligibilityState,
            entitlementState = entitlementState,
        )
        Napier.d(
            tag = TAG,
            message = "[${placement.analyticsName}] canShowAds=$result | " +
                "adsEnabled=$adsEnabled, placementEnabled=$placementEnabled, " +
                "entitlementResolved=${entitlementState.isResolved}, entitlementSubscribed=${entitlementState.isSubscribed}, " +
                "userSubscribed=$isSubscribed, canRequestAds=${eligibilityState.canRequestAds}, " +
                "isSdkReady=${eligibilityState.isSdkReady}, isInitialized=${eligibilityState.isInitialized}",
        )
        result
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false,
        )

    private val inlineFeedRenderGate = combine(
        showAds,
        warmUpNativeAdsUseCase.ads,
        inlineFeedSnapshot,
    ) { canShow, ads, snapshot ->
        inlineFeedGate(canShow, ads, snapshot).canRequest
    }
        .distinctUntilChanged()
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false,
        )

    val state = combine(
        showAds,
        warmUpNativeAdsUseCase.ads,
        inlineFeedSnapshot,
    ) { canShow, ads, snapshot ->
        val gate = inlineFeedGate(canShow, ads, snapshot)
        val placementSlotState = ads[placement]
        val shouldRenderInlineAd = canShow &&
            gate.insertIndices.isNotEmpty() &&
            placementSlotState.shouldRenderInlineAd(
                canRequest = gate.canRequest,
            )
        val slotsByOrdinal = mapInlineSlots(placementSlotState, gate.insertIndices)
        NativeAdState(
            showAds = canShow,
            adInsertAfter = adInsertAfter,
            adInterval = adInterval,
            adMaxCount = adMaxCount,
            adSlotState = placementSlotState,
            ads = ads,
            inlineFeedAd = InlineFeedAdUiState(
                insertIndices = if (shouldRenderInlineAd) gate.insertIndices else persistentListOf(),
                slots = if (shouldRenderInlineAd) slotsByOrdinal else persistentMapOf(),
                shouldRender = shouldRenderInlineAd,
                totalDisplayCount = snapshot.organicItemCount +
                    if (shouldRenderInlineAd) gate.insertIndices.size else 0,
            ),
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NativeAdState(
                adInsertAfter = adInsertAfter,
                adInterval = adInterval,
                adMaxCount = adMaxCount,
            ),
        )

    init {
        observeEagerWarmUp()
        observeInlineFeedWarmUp()
        observeInlineFeedAcquire()
    }

    /**
     * Kick off a single warm-up call as soon as the user is eligible to see
     * ads — before the list snapshot has stabilised. This shaves seconds off
     * "time to first ad" because the mediation waterfall runs in parallel
     * with paging/data hydration instead of after it.
     */
    private fun observeEagerWarmUp() {
        showAds
            .onEach { canShow ->
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] observeEagerWarmUp: canShow=$canShow")
                if (canShow) {
                    warmUpNativeAdsUseCase(placement)
                }
            }
            .launchIn(coroutineScope)
    }

    fun onAction(action: AdAction) {
        Napier.d(tag = TAG, message = "[${placement.analyticsName}] onAction: $action")
        when (action) {
            is AdAction.WarmUp -> {
                if (action.placement == placement) {
                    coroutineScope.launch {
                        warmUpNativeAdsUseCase(placement, action.forceRefresh)
                    }
                }
            }

            is AdAction.Acquire -> {
                if (action.placement == placement) {
                    coroutineScope.launch {
                        acquireNativeAdUseCase(
                            placement = placement,
                            slotKey = action.slotKey,
                            forceRefresh = action.forceRefresh,
                        )
                    }
                }
            }

            is AdAction.Release -> {
                if (action.placement == placement) {
                    coroutineScope.launch {
                        releaseNativeAdUseCase(
                            placement = placement,
                            slotKey = action.slotKey,
                            adInstanceId = action.adInstanceId,
                            destroy = action.destroy,
                        )
                    }
                }
            }

            is AdAction.Refresh -> {
                if (action.placement == placement) {
                    coroutineScope.launch {
                        releaseNativeAdUseCase(
                            placement = placement,
                            adInstanceId = state.value.adSlotState?.activeAdId,
                            destroy = true,
                        )
                        warmUpNativeAdsUseCase(placement, forceRefresh = true)
                        acquireNativeAdUseCase(placement, forceRefresh = true)
                    }
                }
            }

            is AdAction.OnInlineFeedSnapshot -> {
                if (action.placement == placement) {
                    Napier.d(tag = TAG, message = "[${placement.analyticsName}] OnInlineFeedSnapshot: organicItemCount=${action.organicItemCount}, refreshNotLoading=${action.refreshNotLoading}")
                    inlineFeedSnapshot.value = InlineFeedSnapshot(
                        organicItemCount = action.organicItemCount.coerceAtLeast(0),
                        refreshNotLoading = action.refreshNotLoading,
                    )
                }
            }
        }
    }

    private fun observeInlineFeedWarmUp() {
        combine(showAds, warmUpNativeAdsUseCase.ads, inlineFeedSnapshot) { canShow, ads, snapshot ->
            inlineFeedGate(canShow, ads, snapshot).canRequest
        }
            .distinctUntilChanged()
            .onEach { shouldWarmUp ->
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] observeInlineFeedWarmUp: shouldWarmUp=$shouldWarmUp")
                if (shouldWarmUp) {
                    warmUpNativeAdsUseCase(placement)
                }
            }
            .launchIn(coroutineScope)
    }

    private fun observeInlineFeedAcquire() {
        combine(
            warmUpNativeAdsUseCase.ads,
            inlineFeedRenderGate,
            inlineFeedSnapshot,
        ) { ads, shouldRender, snapshot ->
            Triple(ads, shouldRender, snapshot)
        }
            .distinctUntilChanged()
            .onEach { (ads, shouldRender, snapshot) ->
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] observeInlineFeedAcquire: shouldRender=$shouldRender, organicItems=${snapshot.organicItemCount}, refreshNotLoading=${snapshot.refreshNotLoading}")
                if (!shouldRender) return@onEach
                val gate = inlineFeedGate(showAds.value, ads, snapshot)
                val placementSlotState = ads[placement]
                acquireMissingInlineSlots(gate.insertIndices, placementSlotState)
            }
            .launchIn(coroutineScope)
    }

    private suspend fun acquireMissingInlineSlots(
        insertIndices: ImmutableList<Int>,
        slotState: NativeAdSlotState?,
    ) {
        if (insertIndices.isEmpty()) return
        val ordinalCount = insertIndices.size
        val existingSlots = slotState?.slots.orEmpty()
        val isLoading = slotState?.isLoading == true
        // Once the pool reports `hasFailed`, back off the inline acquire path.
        // Otherwise every state emission would re-trigger `acquire`, which
        // re-runs the (already failing) mediation waterfall in a tight loop.
        // The pool will recover on the next user-initiated refresh / screen
        // re-entry / TTL expiry.
        val hasFailed = slotState?.hasFailed == true && existingSlots.isEmpty()
        Napier.d(tag = TAG, message = "[${placement.analyticsName}] acquireMissingInlineSlots: ordinals=$ordinalCount, existing=${existingSlots.size}, isLoading=$isLoading, hasFailed=$hasFailed")
        for (ordinal in 0 until ordinalCount) {
            val key = inlineSlotKey(ordinal)
            if (existingSlots.containsKey(key)) continue
            if (isLoading || hasFailed) {
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] acquireMissingInlineSlots: BREAK at ordinal=$ordinal (isLoading=$isLoading, hasFailed=$hasFailed)")
                break
            }
            Napier.d(tag = TAG, message = "[${placement.analyticsName}] acquireMissingInlineSlots: acquiring ordinal=$ordinal ($key)")
            acquireNativeAdUseCase(placement, slotKey = key)
        }
        // Release ordinals that are no longer used (e.g. list shrunk).
        val staleKeys = existingSlots.keys.filter { key ->
            key.startsWith(INLINE_SLOT_KEY_PREFIX) &&
                ordinalFromSlotKey(key)?.let { it >= ordinalCount } == true
        }
        staleKeys.forEach { key ->
            val activeId = existingSlots[key]?.adId
            releaseNativeAdUseCase(
                placement = placement,
                slotKey = key,
                adInstanceId = activeId,
                destroy = true,
            )
        }
    }

    private fun mapInlineSlots(
        slotState: NativeAdSlotState?,
        insertIndices: ImmutableList<Int>,
    ): ImmutableMap<Int, NativeAdActiveSlot> {
        if (slotState == null || insertIndices.isEmpty()) return persistentMapOf()
        val slots = slotState.slots
        val builder = HashMap<Int, NativeAdActiveSlot>(insertIndices.size)
        for (ordinal in insertIndices.indices) {
            slots[inlineSlotKey(ordinal)]?.let { active ->
                builder[ordinal] = active
            }
        }
        return builder.toImmutableMap()
    }

    private fun inlineFeedGate(
        canShow: Boolean,
        @Suppress("UNUSED_PARAMETER") ads: Map<AdPlacement, NativeAdSlotState>,
        snapshot: InlineFeedSnapshot,
    ): InlineFeedGate {
        val insertIndices = inlineAdInsertIndices(
            organicItemCount = snapshot.organicItemCount,
            firstAfter = adInsertAfter,
            intervalN = adInterval,
            maxAds = adMaxCount,
        ).toImmutableList()
        val canRequest = canShow &&
            insertIndices.isNotEmpty() &&
            snapshot.refreshNotLoading
        Napier.d(
            tag = TAG,
            message = "[${placement.analyticsName}] inlineFeedGate: canRequest=$canRequest " +
                "(canShow=$canShow, indices=${insertIndices.size}, refreshNotLoading=${snapshot.refreshNotLoading}, " +
                "organicItems=${snapshot.organicItemCount})",
        )
        return InlineFeedGate(
            insertIndices = insertIndices,
            canRequest = canRequest,
        )
    }

    private fun inlineSlotKey(ordinal: Int): String = "$INLINE_SLOT_KEY_PREFIX$ordinal"

    private fun NativeAdSlotState?.shouldRenderInlineAd(canRequest: Boolean): Boolean {
        return shouldRenderInlineAdSlot(
            canRequest = canRequest,
            hasFailed = this?.hasFailed == true,
            isLoading = this?.isLoading == true,
            hasActiveSlots = this?.slots?.isNotEmpty() == true,
        )
    }

    private fun ordinalFromSlotKey(key: String): Int? {
        if (!key.startsWith(INLINE_SLOT_KEY_PREFIX)) return null
        return key.removePrefix(INLINE_SLOT_KEY_PREFIX).toIntOrNull()
    }

    private data class InlineFeedSnapshot(
        val organicItemCount: Int = 0,
        val refreshNotLoading: Boolean = false,
    )

    private data class InlineFeedGate(
        val insertIndices: ImmutableList<Int>,
        val canRequest: Boolean,
    )
}
