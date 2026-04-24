package pl.cuyer.rusthub.presentation.features.ads

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ads.AcquireNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.ReleaseNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.WarmUpNativeAdsUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys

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

    private val adInsertAfter = remoteConfig.getLong(RemoteConfigKeys.ADS_INLINE_INSERT_AFTER)
        .toInt()
        .coerceAtLeast(1)

    private val placementEnabledKey = when (placement) {
        AdPlacement.SERVER_LIST -> RemoteConfigKeys.ADS_SERVER_LIST_ENABLED
        AdPlacement.ITEM_LIST -> RemoteConfigKeys.ADS_ITEM_LIST_ENABLED
        AdPlacement.MONUMENT_LIST -> RemoteConfigKeys.ADS_MONUMENT_LIST_ENABLED
        AdPlacement.SERVER_DETAILS -> null
    }

    private val showAds = combine(
        getUserUseCase(),
        adsSessionCoordinator.state,
        adsEntitlementCoordinator.state,
    ) { user, eligibilityState, entitlementState ->
        canShowAds(
            cachedUserSubscribed = user?.subscribed == true,
            placementEnabled = placementEnabledKey?.let(remoteConfig::getBoolean) ?: true,
            adsEnabled = remoteConfig.getBoolean(RemoteConfigKeys.FEATURE_ADS_ENABLED),
            eligibilityState = eligibilityState,
            entitlementState = entitlementState,
        )
    }

    val state = combine(showAds, warmUpNativeAdsUseCase.ads) { canShow, ads ->
        NativeAdState(
            showAds = canShow,
            adInsertAfter = adInsertAfter,
            adSlotState = ads[placement],
            ads = ads,
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NativeAdState(),
        )

    fun onAction(action: AdAction) {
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
                        acquireNativeAdUseCase(placement, action.forceRefresh)
                    }
                }
            }

            is AdAction.Release -> {
                if (action.placement == placement) {
                    coroutineScope.launch {
                        releaseNativeAdUseCase(
                            placement = placement,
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
        }
    }
}
