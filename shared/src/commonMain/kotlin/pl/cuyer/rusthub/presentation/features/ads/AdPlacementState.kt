package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable

@Immutable
data class AdPlacementState(
    /**
     * Whether the banner may be shown (consent + entitlement + remote-config
     * gating all satisfied). The host renders its banner directly off this flag.
     */
    val showAds: Boolean = false,
    /** True while the rewarded-ad "remove ads" offer dialog should be shown. */
    val showRemoveAdsOffer: Boolean = false,
    /** Mirrors [RewardedAdManager.isReady] — controls whether the offer dialog CTA is enabled. */
    val isRewardedAdReady: Boolean = false,
)
