package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
data class NativeAdSlotState(
    val activeAd: NativeAdWrapper? = null,
    val activeAdId: String? = null,
    val availableCount: Int = 0,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
    val containsVideo: Boolean = false,
)
