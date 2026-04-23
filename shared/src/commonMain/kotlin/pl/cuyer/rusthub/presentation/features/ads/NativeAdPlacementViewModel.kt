package pl.cuyer.rusthub.presentation.features.ads

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.usecase.ads.AcquireNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.ReleaseNativeAdUseCase
import pl.cuyer.rusthub.domain.usecase.ads.WarmUpNativeAdsUseCase

class NativeAdPlacementViewModel(
    private val placement: AdPlacement,
    private val warmUpNativeAdsUseCase: WarmUpNativeAdsUseCase,
    private val acquireNativeAdUseCase: AcquireNativeAdUseCase,
    private val releaseNativeAdUseCase: ReleaseNativeAdUseCase,
) : BaseViewModel() {

    val state = warmUpNativeAdsUseCase.ads
        .map { ads -> NativeAdState(ads = ads) }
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
                            adInstanceId = state.value.ads[placement]?.activeAdId,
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
