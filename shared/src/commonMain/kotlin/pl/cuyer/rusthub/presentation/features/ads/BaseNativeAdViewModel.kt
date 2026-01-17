package pl.cuyer.rusthub.presentation.features.ads

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.usecase.ads.ClearNativeAdsUseCase
import pl.cuyer.rusthub.domain.usecase.ads.GetNativeAdUseCase

open class BaseNativeAdViewModel(
    private val getNativeAdUseCase: GetNativeAdUseCase,
    private val clearNativeAdsUseCase: ClearNativeAdsUseCase
) : BaseViewModel() {

    protected val usedAdIds = mutableSetOf<String>()

    val state = getNativeAdUseCase.ads
        .mapNotNull { ads -> NativeAdState(ads = ads) }
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = NativeAdState()
        )

    fun onAction(action: AdAction) {
        when (action) {
            AdAction.Clear -> clear()
            is AdAction.LoadAd -> loadAd(action.adId, action.forceRefresh)
        }
    }

    private fun loadAd(adId: String, forceRefresh: Boolean) {
        usedAdIds.add(adId)
        coroutineScope.launch {
            getNativeAdUseCase(adId, forceRefresh)
        }
    }

    open fun clear() {
        val adIdsToClear = usedAdIds.toSet()
        usedAdIds.clear()
        if (adIdsToClear.isEmpty()) {
            return
        }
        coroutineScope.launch {
            adIdsToClear.forEach { adId ->
                clearNativeAdsUseCase(adId)
            }
        }
    }
}
