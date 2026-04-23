package pl.cuyer.rusthub.domain.usecase.ads

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class WarmUpNativeAdsUseCase(private val repository: NativeAdRepository) {
    val ads: Flow<Map<AdPlacement, NativeAdSlotState>> = repository.ads

    suspend operator fun invoke(
        placement: AdPlacement,
        forceRefresh: Boolean = false,
    ) {
        repository.warmUp(placement, forceRefresh)
    }
}
