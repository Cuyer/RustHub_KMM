package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState

@Immutable
data class NativeAdState(
    val ads: Map<AdPlacement, NativeAdSlotState> = emptyMap()
)
