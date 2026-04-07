package pl.cuyer.rusthub.presentation.features.ads

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.usecase.ads.ClearNativeAdsUseCase
import pl.cuyer.rusthub.domain.usecase.ads.GetNativeAdUseCase

open class BaseNativeAdViewModel(
    private val getNativeAdUseCase: GetNativeAdUseCase,
    private val clearNativeAdsUseCase: ClearNativeAdsUseCase
) : BaseViewModel() {

    protected val usedPlacements = mutableSetOf<AdPlacement>()

    val state = getNativeAdUseCase.ads
        .map { ads -> NativeAdState(ads = ads) }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NativeAdState()
        )

    fun onAction(action: AdAction) {
        when (action) {
            is AdAction.LoadAd -> loadAd(action.placement, action.forceRefresh)
        }
    }

    private fun loadAd(placement: AdPlacement, forceRefresh: Boolean) {
        usedPlacements.add(placement)
        coroutineScope.launch {
            getNativeAdUseCase(placement, forceRefresh)
        }
    }

    open fun clear() {
        val placementsToClear = usedPlacements.toSet()
        usedPlacements.clear()
        if (placementsToClear.isEmpty()) {
            return
        }
        coroutineScope.launch {
            placementsToClear.forEach { placement ->
                clearNativeAdsUseCase(placement)
            }
        }
    }
}
