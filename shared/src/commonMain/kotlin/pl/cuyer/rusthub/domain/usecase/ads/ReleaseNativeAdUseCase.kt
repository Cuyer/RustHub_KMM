package pl.cuyer.rusthub.domain.usecase.ads

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class ReleaseNativeAdUseCase(private val repository: NativeAdRepository) {
    suspend operator fun invoke(
        placement: AdPlacement,
        adInstanceId: String?,
        destroy: Boolean,
    ) {
        repository.release(
            placement = placement,
            adInstanceId = adInstanceId,
            destroy = destroy,
        )
    }
}
