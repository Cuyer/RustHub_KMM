package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.RemoveAdsAdChain

private const val TAG = "ads_diag_vm"

/**
 * Drives whether the [AdPlacement] it was created for is eligible to show,
 * plus the "remove ads" offer surfaced from the banner's dismiss button.
 * Creatives are loaded by the platform UI or by their own controller, so this
 * view model only decides *whether* ads are eligible (consent + entitlement +
 * remote-config gating). Confirming the offer runs [RemoveAdsAdChain], which
 * always resolves — via an ad or, when no ad can be delivered through no
 * fault of the user, a grace grant.
 */
class AdPlacementViewModel(
    private val placement: AdPlacement,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val removeAdsAdChain: RemoveAdsAdChain,
) : BaseViewModel() {

    private val _showRemoveAdsOffer = MutableStateFlow(false)

    private val placementEnabledKey = when (placement) {
        AdPlacement.BANNER -> RemoteConfigKeys.ADS_BANNER_ENABLED
        AdPlacement.FARMING_RESULT -> RemoteConfigKeys.ADS_FARMING_RESULT_ENABLED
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

    val state = combine(showAds, _showRemoveAdsOffer) { canShow, showOffer ->
        AdPlacementState(
            showAds = canShow,
            showRemoveAdsOffer = showOffer,
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AdPlacementState(),
        )

    init {
        preloadWhenConsented()
    }

    /**
     * Warms the "remove ads" formats only once UMP says ads may be requested.
     * The consent form runs on the first signed-in screen, which is the same
     * screen this view model is created on — an unconditional preload here
     * would fire ad requests while that form is still on top of the user.
     */
    private fun preloadWhenConsented() {
        coroutineScope.launch {
            adsSessionCoordinator.state.first { it.canRequestAds }
            removeAdsAdChain.startPreloading()
        }
    }

    fun onAction(action: AdAction) {
        Napier.d(tag = TAG, message = "[${placement.analyticsName}] onAction: $action")
        when (action) {
            is AdAction.RequestRemoveAds -> {
                _showRemoveAdsOffer.update { true }
            }

            is AdAction.WatchRewardedAd -> {
                _showRemoveAdsOffer.update { false }
                removeAdsAdChain.requestRemoveAds(
                    activity = action.activity,
                    onGranted = { durationMs ->
                        adsEntitlementCoordinator.grantTemporarySuppression(durationMs)
                    },
                    onDeclined = {
                        // User closed the ad before earning the reward — no
                        // suppression granted.
                    },
                )
            }

            is AdAction.DismissRemoveAdsOffer -> {
                _showRemoveAdsOffer.update { false }
            }
        }
    }
}
