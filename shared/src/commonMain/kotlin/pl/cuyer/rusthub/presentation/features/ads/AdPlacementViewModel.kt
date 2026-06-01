package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.InlineAdPolicy
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.model.ads.inlineAdInsertIndices
import pl.cuyer.rusthub.domain.model.ads.resolvedInsertAfter
import pl.cuyer.rusthub.domain.model.ads.resolvedInterval
import pl.cuyer.rusthub.domain.model.ads.resolvedMaxCount
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.RewardedAdManager
import pl.cuyer.rusthub.util.getAdRemotePolicy

private const val TAG = "ads_diag_vm"

/**
 * Drives banner-ad placement for a single [AdPlacement].
 *
 * Feed placements expose inline insertion indices so the host can splice banner
 * rows into the list; detail placements simply expose [AdPlacementState.showAds]
 * and render a single banner off it. The actual banner creative loads itself
 * inside the platform UI, so this view model only decides *whether* and *where*
 * ads are eligible to appear, plus the rewarded "remove ads" offer.
 */
class AdPlacementViewModel(
    private val placement: AdPlacement,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val rewardedAdManager: RewardedAdManager,
) : BaseViewModel() {
    private val adPolicy = MutableStateFlow(remoteConfig.getAdRemotePolicy())

    private data class RemoveAdsUiState(
        val showOffer: Boolean = false,
        val isAdReady: Boolean = false,
    )
    private val _removeAdsUiState = MutableStateFlow(RemoveAdsUiState())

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

    val state = combine(
        showAds,
        inlineFeedSnapshot,
        adPolicy,
        _removeAdsUiState,
    ) { canShow, snapshot, policy, removeAds ->
        val inlinePolicy = policy.feed.inline
        val insertIndices = inlineFeedInsertIndices(canShow, snapshot, inlinePolicy)
        val shouldRender = canShow && insertIndices.isNotEmpty() && snapshot.refreshNotLoading
        AdPlacementState(
            showAds = canShow,
            adInsertAfter = inlinePolicy.resolvedInsertAfter(),
            adInterval = inlinePolicy.resolvedInterval(),
            adMaxCount = inlinePolicy.resolvedMaxCount(),
            inlineFeedAd = InlineFeedAdUiState(
                insertIndices = if (shouldRender) insertIndices else persistentListOf(),
                shouldRender = shouldRender,
                totalDisplayCount = snapshot.organicItemCount +
                    if (shouldRender) insertIndices.size else 0,
            ),
            showRemoveAdsOffer = removeAds.showOffer,
            isRewardedAdReady = removeAds.isAdReady,
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AdPlacementState(
                adInsertAfter = adPolicy.value.feed.inline.resolvedInsertAfter(),
                adInterval = adPolicy.value.feed.inline.resolvedInterval(),
                adMaxCount = adPolicy.value.feed.inline.resolvedMaxCount(),
            ),
        )

    init {
        observeRemoteAdPolicy()
        observeRewardedAdReady()
        rewardedAdManager.startPreloading()
    }

    private fun observeRewardedAdReady() {
        rewardedAdManager.isReady
            .onEach { ready -> _removeAdsUiState.update { it.copy(isAdReady = ready) } }
            .launchIn(coroutineScope)
    }

    fun onAction(action: AdAction) {
        Napier.d(tag = TAG, message = "[${placement.analyticsName}] onAction: $action")
        when (action) {
            is AdAction.OnInlineFeedSnapshot -> {
                if (action.placement == placement) {
                    inlineFeedSnapshot.update {
                        InlineFeedSnapshot(
                            organicItemCount = action.organicItemCount.coerceAtLeast(0),
                            refreshNotLoading = action.refreshNotLoading,
                        )
                    }
                }
            }

            is AdAction.RequestRemoveAds -> {
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] RequestRemoveAds: showing offer dialog")
                _removeAdsUiState.update { it.copy(showOffer = true) }
            }

            is AdAction.WatchRewardedAd -> {
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] WatchRewardedAd")
                _removeAdsUiState.update { it.copy(showOffer = false) }
                rewardedAdManager.showAd(
                    activity = action.activity,
                    onRewarded = { durationMs ->
                        adsEntitlementCoordinator.grantTemporarySuppression(durationMs)
                    },
                    onDismissed = {},
                    onFailed = { reason ->
                        Napier.w(tag = TAG, message = "[${placement.analyticsName}] rewarded ad failed: $reason")
                    },
                )
            }

            is AdAction.DismissRemoveAdsOffer -> {
                Napier.d(tag = TAG, message = "[${placement.analyticsName}] DismissRemoveAdsOffer")
                _removeAdsUiState.update { it.copy(showOffer = false) }
            }
        }
    }

    private fun observeRemoteAdPolicy() {
        coroutineScope.launch {
            remoteConfig.fetchAndActivate()
            val policy = remoteConfig.getAdRemotePolicy()
            Napier.d(
                tag = TAG,
                message = "[${placement.analyticsName}] remote ad policy: inline=${policy.feed.inline}",
            )
            adPolicy.update { policy }
        }
    }

    private fun inlineFeedInsertIndices(
        canShow: Boolean,
        snapshot: InlineFeedSnapshot,
        policy: InlineAdPolicy,
    ): ImmutableList<Int> {
        if (!canShow || !snapshot.refreshNotLoading) return persistentListOf()
        val resolvedInsertAfter = policy.resolvedInsertAfter()
        // Server list treats the remote-config `insertAfter` value as the
        // 1-based slot the ad should occupy, so the underlying
        // 0-based-after-N-organic-items algorithm needs one less.
        val insertAfter = if (placement == AdPlacement.SERVER_LIST) {
            resolvedInsertAfter - 1
        } else {
            resolvedInsertAfter
        }
        return inlineAdInsertIndices(
            organicItemCount = snapshot.organicItemCount,
            firstAfter = insertAfter,
            intervalN = policy.resolvedInterval(),
            maxAds = policy.resolvedMaxCount(),
        ).toImmutableList()
    }

    private data class InlineFeedSnapshot(
        val organicItemCount: Int = 0,
        val refreshNotLoading: Boolean = false,
    )
}
