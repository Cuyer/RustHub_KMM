package pl.cuyer.rusthub.presentation.features.ads

import io.github.aakira.napier.Napier
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.remove_ads_granted
import pl.cuyer.rusthub.remove_ads_granted_grace
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.canShowAds
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.RemoveAdsAdChain
import pl.cuyer.rusthub.util.RemoveAdsGrant
import pl.cuyer.rusthub.util.StringProvider

private const val TAG = "ads_diag_vm"

/**
 * Drives whether the [AdPlacement] it was created for is eligible to show,
 * plus the "remove ads" offer surfaced from the banner's dismiss button.
 * Creatives are loaded by the platform UI or by their own controller, so this
 * view model only decides *whether* ads are eligible (consent + entitlement +
 * remote-config gating). The rewarded formats load only once the offer is
 * confirmed (see [RemoveAdsAdChain.requestRemoveAdsWhenReady]), which waits
 * for one and runs the chain, which always resolves — via an ad or, when no ad
 * can be delivered through no fault of the user, a grace grant.
 */
class AdPlacementViewModel(
    private val placement: AdPlacement,
    private val getUserUseCase: GetUserUseCase,
    private val remoteConfig: RemoteConfig,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val removeAdsAdChain: RemoveAdsAdChain,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _showRemoveAdsOffer = MutableStateFlow(false)
    private val _isFindingAd = MutableStateFlow(false)
    private var findingJob: Job? = null

    private val placementEnabledKey = when (placement) {
        AdPlacement.BANNER -> RemoteConfigKeys.ADS_BANNER_ENABLED
        AdPlacement.FARMING_RESULT -> RemoteConfigKeys.ADS_FARMING_RESULT_ENABLED
        AdPlacement.ELECTRICITY_PLAN -> RemoteConfigKeys.ADS_ELECTRICITY_ENABLED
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

    val state = combine(showAds, _showRemoveAdsOffer, _isFindingAd) { canShow, showOffer, finding ->
        AdPlacementState(
            showAds = canShow,
            showRemoveAdsOffer = showOffer,
            isFindingAd = finding,
        )
    }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AdPlacementState(),
        )

    fun onAction(action: AdAction) {
        Napier.d(tag = TAG, message = "[${placement.analyticsName}] onAction: $action")
        when (action) {
            is AdAction.RequestRemoveAds -> {
                // Nothing loads yet. Most people who open the offer close it,
                // and a creative loaded for them is never shown; the tap on
                // "watch" loads one and the dialog says it is finding it.
                _showRemoveAdsOffer.update { true }
            }

            is AdAction.WatchRewardedAd -> {
                if (findingJob?.isActive == true) return
                findingJob = coroutineScope.launch {
                    _isFindingAd.update { true }
                    try {
                        removeAdsAdChain.requestRemoveAdsWhenReady(
                            activity = action.activity,
                            onGranted = { durationMs, grant ->
                                adsEntitlementCoordinator.grantTemporarySuppression(durationMs)
                                announceGrant(grant)
                            },
                            onDeclined = {
                                // User closed the ad before earning the reward — no
                                // suppression granted.
                            },
                        )
                    } finally {
                        _isFindingAd.update { false }
                        _showRemoveAdsOffer.update { false }
                    }
                }
            }

            is AdAction.DismissRemoveAdsOffer -> {
                findingJob?.cancel()
                _isFindingAd.update { false }
                _showRemoveAdsOffer.update { false }
            }
        }
    }

    /**
     * Tells the user what just happened. The grace path is otherwise silent and
     * instantaneous — the ad chain resolves without ever presenting anything —
     * so from the user's side the button appeared to do nothing while quietly
     * handing them a shorter window than the offer promised.
     */
    private fun announceGrant(grant: RemoveAdsGrant) {
        val message = when (grant) {
            RemoveAdsGrant.EARNED -> stringProvider.get(SharedRes.strings.remove_ads_granted)
            RemoveAdsGrant.GRACE -> stringProvider.get(SharedRes.strings.remove_ads_granted_grace)
        }
        coroutineScope.launch { snackbarController.sendEvent(SnackbarEvent(message = message)) }
    }
}
