package pl.cuyer.rusthub.presentation.features.ads

import pl.cuyer.rusthub.domain.usecase.ads.ClearNativeAdsUseCase
import pl.cuyer.rusthub.domain.usecase.ads.GetNativeAdUseCase

actual class NativeAdViewModel actual constructor(
    getNativeAdUseCase: GetNativeAdUseCase,
    clearNativeAdsUseCase: ClearNativeAdsUseCase
) : BaseNativeAdViewModel(
    getNativeAdUseCase,
    clearNativeAdsUseCase
) {
    private fun disposeAds() {
        usedAdIds.forEach { adId ->
            state.value.ads[adId]?.destroy()
        }
    }

    override fun onCleared() {
        disposeAds()
        clear()
        super.onCleared()
    }
}
