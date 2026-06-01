package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.RewardedAdManager

private const val TAG = "ads_diag_vm"

/**
 * Drives whether the single [AdPlacement.BANNER] anchored above the bottom
 * navigation bar is eligible to show, plus the rewarded "remove ads" offer
 * surfaced from the banner's dismiss button. The banner creative loads itself
 * inside the platform UI, so this view model only decides *whether* ads are
 * eligible (consent + entitlement + remote-config gating).
 */
class AdPlacementViewModel(
    private val placement: AdPlacement,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val rewardedAdManager: RewardedAdManager,
) : BaseViewModel() {

    private data class RemoveAdsUiState(
        val showOffer: Boolean = false,
        val isAdReady: Boolean = false,
    )
    private val _removeAdsUiState = MutableStateFlow(RemoveAdsUiState())

    private val placementEnabledKey = when (placement) {
        AdPlacement.BANNER -> RemoteConfigKeys.ADS_BANNER_ENABLED
    }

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

    val state = combine(showAds, _removeAdsUiState) { canShow, removeAds ->
        AdPlacementState(
            showAds = canShow,
            showRemoveAdsOffer = removeAds.showOffer,
            isRewardedAdReady = removeAds.isAdReady,
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AdPlacementState(),
        )

    init {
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
            is AdAction.RequestRemoveAds -> {
                _removeAdsUiState.update { it.copy(showOffer = true) }
            }

            is AdAction.WatchRewardedAd -> {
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
                _removeAdsUiState.update { it.copy(showOffer = false) }
            }
        }
    }
}
