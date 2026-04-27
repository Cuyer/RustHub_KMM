package pl.cuyer.rusthub.domain.usecase.ads

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class AcquireNativeAdUseCase(private val repository: NativeAdRepository) {
    suspend operator fun invoke(
        placement: AdPlacement,
        slotKey: String = PRIMARY_AD_SLOT,
        forceRefresh: Boolean = false,
    ) {
        repository.acquire(placement, slotKey, forceRefresh)
    }
}
