package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys

private const val TAG = "ads_diag_vm"

/**
 * Drives whether the single [AdPlacement.BANNER] anchored above the bottom
 * navigation bar is eligible to show. The banner creative loads itself inside
 * the platform UI, so this view model only decides *whether* ads are eligible
 * (consent + entitlement + remote-config gating).
 */
class AdPlacementViewModel(
    private val placement: AdPlacement,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
) : BaseViewModel() {

    private val placementEnabledKey = when (placement) {
        AdPlacement.BANNER -> RemoteConfigKeys.ADS_BANNER_ENABLED
    }

    val state = combine(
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
        .map { AdPlacementState(showAds = it) }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AdPlacementState(),
        )
}
