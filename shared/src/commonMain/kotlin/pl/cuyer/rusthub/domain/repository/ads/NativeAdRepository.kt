package pl.cuyer.rusthub.domain.repository.ads

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT

interface NativeAdRepository {
    val ads: Flow<Map<AdPlacement, NativeAdSlotState>>

    suspend fun warmUp(placement: AdPlacement, forceRefresh: Boolean = false)

    suspend fun acquire(
        placement: AdPlacement,
        slotKey: String = PRIMARY_AD_SLOT,
        forceRefresh: Boolean = false,
    )

    suspend fun release(
        placement: AdPlacement,
        slotKey: String = PRIMARY_AD_SLOT,
        adInstanceId: String?,
        destroy: Boolean,
    )

    suspend fun clear(placement: AdPlacement)
    fun clearAll()
}
