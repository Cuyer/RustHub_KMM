package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

const val PRIMARY_AD_SLOT = "primary"

@Immutable
data class NativeAdActiveSlot(
    val ad: NativeAdWrapper,
    val adId: String,
    val containsVideo: Boolean = false,
)

@Immutable
data class NativeAdSlotState(
    /**
     * Convenience pointer to the primary slot's ad — kept for backward compatibility
     * with single-slot consumers (server/item/monument details).
     */
    val activeAd: NativeAdWrapper? = null,
    val activeAdId: String? = null,
    val availableCount: Int = 0,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
    val containsVideo: Boolean = false,
    /**
     * Active ads keyed by `slotKey`. Used by feed screens that show multiple
     * inline ads simultaneously.
     */
    val slots: Map<String, NativeAdActiveSlot> = emptyMap(),
)
