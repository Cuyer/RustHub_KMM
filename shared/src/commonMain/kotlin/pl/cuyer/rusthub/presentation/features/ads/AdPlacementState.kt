package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class AdPlacementState(
    /**
     * Whether ads may be shown for this placement (consent + entitlement +
     * remote-config gating all satisfied). Detail screens render their banner
     * directly off this flag.
     */
    val showAds: Boolean = false,
    val adInsertAfter: Int = 1,
    val adInterval: Int = 0,
    val adMaxCount: Int = 1,
    val inlineFeedAd: InlineFeedAdUiState = InlineFeedAdUiState(),
    /** True while the rewarded-ad offer dialog should be shown. */
    val showRemoveAdsOffer: Boolean = false,
    /** Mirrors [RewardedAdManager.isReady] — controls whether the offer dialog CTA is enabled. */
    val isRewardedAdReady: Boolean = false,
)

@Immutable
data class InlineFeedAdUiState(
    /**
     * Display-list indices (after ads have been spliced in) at which a banner
     * ad row should be inserted in a feed.
     */
    val insertIndices: ImmutableList<Int> = persistentListOf(),
    val shouldRender: Boolean = false,
    val totalDisplayCount: Int = 0,
)
