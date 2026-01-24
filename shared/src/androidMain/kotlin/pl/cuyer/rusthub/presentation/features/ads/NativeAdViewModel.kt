package pl.cuyer.rusthub.presentation.features.ads

import pl.cuyer.rusthub.domain.usecase.ads.ClearNativeAdsUseCase
import pl.cuyer.rusthub.domain.usecase.ads.GetNativeAdUseCase

actual class NativeAdViewModel actual constructor(
    getNativeAdUseCase: GetNativeAdUseCase,
    clearNativeAdsUseCase: ClearNativeAdsUseCase
) : BaseNativeAdViewModel(
    getNativeAdUseCase,
    clearNativeAdsUseCase
)
