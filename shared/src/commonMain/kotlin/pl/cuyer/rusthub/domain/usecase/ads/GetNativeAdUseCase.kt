package pl.cuyer.rusthub.domain.usecase.ads

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class GetNativeAdUseCase(private val repository: NativeAdRepository) {
    val ads = repository.ads

    suspend operator fun invoke(placement: AdPlacement, forceRefresh: Boolean = false) {
        repository.load(placement, forceRefresh)
    }
}
