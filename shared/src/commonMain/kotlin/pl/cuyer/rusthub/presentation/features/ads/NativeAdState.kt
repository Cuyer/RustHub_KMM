package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdActiveSlot
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState

@Immutable
data class NativeAdState(
    val showAds: Boolean = false,
    val adInsertAfter: Int = 1,
    val adInterval: Int = 0,
    val adMaxCount: Int = 1,
    val adSlotState: NativeAdSlotState? = null,
    val ads: Map<AdPlacement, NativeAdSlotState> = emptyMap(),
    val inlineFeedAd: InlineFeedAdUiState = InlineFeedAdUiState(),
    /** True while the rewarded-ad offer dialog should be shown. */
    val showRemoveAdsOffer: Boolean = false,
    /** Mirrors [RewardedAdManager.isReady] — controls whether the offer dialog CTA is enabled. */
    val isRewardedAdReady: Boolean = false,
)

@Immutable
data class InlineFeedAdUiState(
    val insertIndices: ImmutableList<Int> = persistentListOf(),
    val slots: ImmutableMap<Int, NativeAdActiveSlot> = persistentMapOf(),
    val shouldRender: Boolean = false,
    val totalDisplayCount: Int = 0,
    /** True when the native ad pool has reached a terminal failure for this
     *  placement, so the slot should display a banner fallback instead. */
    val hasFailed: Boolean = false,
)
