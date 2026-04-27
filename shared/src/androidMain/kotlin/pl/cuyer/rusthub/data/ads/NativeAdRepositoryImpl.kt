package pl.cuyer.rusthub.data.ads

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class NativeAdRepositoryImpl(
    private val poolManager: NativeAdPoolManager,
) : NativeAdRepository {
    override val ads: Flow<Map<AdPlacement, NativeAdSlotState>> = poolManager.state

    override suspend fun warmUp(placement: AdPlacement, forceRefresh: Boolean) {
        poolManager.warmUp(placement, forceRefresh)
    }

    override suspend fun acquire(
        placement: AdPlacement,
        slotKey: String,
        forceRefresh: Boolean,
    ) {
        poolManager.acquire(placement, slotKey, forceRefresh)
    }

    override suspend fun release(
        placement: AdPlacement,
        slotKey: String,
        adInstanceId: String?,
        destroy: Boolean,
    ) {
        poolManager.release(placement, slotKey, adInstanceId, destroy)
    }

    override suspend fun clear(placement: AdPlacement) {
        poolManager.clear(placement)
    }

    override fun clearAll() {
        poolManager.clearAll()
    }
}
