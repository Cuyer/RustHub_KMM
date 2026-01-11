package pl.cuyer.rusthub.domain.usecase.ads

import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class GetNativeAdUseCase(private val repository: NativeAdRepository) {
    val ads = repository.ads

    suspend operator fun invoke(adId: String) {
        repository.load(adId)
    }
}
