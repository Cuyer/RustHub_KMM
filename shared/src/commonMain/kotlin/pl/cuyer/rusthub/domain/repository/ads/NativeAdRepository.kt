package pl.cuyer.rusthub.domain.repository.ads

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState

interface NativeAdRepository {
    val ads: Flow<Map<AdPlacement, NativeAdSlotState>>
    suspend fun warmUp(placement: AdPlacement, forceRefresh: Boolean = false)
    suspend fun acquire(placement: AdPlacement, forceRefresh: Boolean = false)
    suspend fun release(
        placement: AdPlacement,
        adInstanceId: String?,
        destroy: Boolean,
    )
    suspend fun clear(placement: AdPlacement)
    fun clearAll()
}
