package pl.cuyer.rusthub.data.ads

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.domain.repository.ads.NativeAdRepository

class NativeAdRepositoryImpl : NativeAdRepository {
    private val adsState = MutableStateFlow<Map<String, NativeAdWrapper?>>(emptyMap())
    override val ads: Flow<Map<String, NativeAdWrapper?>> = adsState.asStateFlow()

    override suspend fun load(adId: String) {
        adsState.update { current -> current + (adId to null) }
    }

    override suspend fun clear() {
        adsState.value = emptyMap()
    }
}
