package pl.cuyer.rusthub.data.ads

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class NativeAdRepositoryImpl : NativeAdRepository {
    private val adsState = MutableStateFlow<Map<AdPlacement, NativeAdSlotState>>(emptyMap())
    override val ads: Flow<Map<AdPlacement, NativeAdSlotState>> = adsState.asStateFlow()

    override suspend fun warmUp(placement: AdPlacement, forceRefresh: Boolean) {
        if (!forceRefresh && adsState.value.containsKey(placement)) {
            return
        }
        adsState.update { current ->
            current + (placement to NativeAdSlotState(hasFailed = true))
        }
    }

    override suspend fun acquire(
        placement: AdPlacement,
        slotKey: String,
        forceRefresh: Boolean,
    ) {
        warmUp(placement, forceRefresh)
    }

    override suspend fun release(
        placement: AdPlacement,
        slotKey: String,
        adInstanceId: String?,
        destroy: Boolean,
    ) = Unit

    override suspend fun clear(placement: AdPlacement) {
        adsState.update { current -> current - placement }
    }

    override fun clearAll() {
        adsState.value = emptyMap()
    }
}
