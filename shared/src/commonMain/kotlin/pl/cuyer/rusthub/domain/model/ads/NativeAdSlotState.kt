package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
data class NativeAdSlotState(
    val ad: NativeAdWrapper? = null,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
)
