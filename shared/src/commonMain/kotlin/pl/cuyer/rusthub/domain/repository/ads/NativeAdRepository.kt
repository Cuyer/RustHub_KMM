package pl.cuyer.rusthub.domain.repository.ads

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper

interface NativeAdRepository {
    val ads: Flow<Map<String, NativeAdWrapper?>>
    suspend fun load(adId: String)
    suspend fun clear()
}
