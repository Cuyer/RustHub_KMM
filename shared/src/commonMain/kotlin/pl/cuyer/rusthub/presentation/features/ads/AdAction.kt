package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ads.AdPlacement

@Immutable
sealed interface AdAction {
    @Immutable
    data class OnInlineFeedSnapshot(
        val placement: AdPlacement,
        val organicItemCount: Int,
        val refreshNotLoading: Boolean,
    ) : AdAction

    /** User tapped the X / dismiss button on a banner ad. Shows the rewarded-ad offer dialog. */
    @Immutable
    data object RequestRemoveAds : AdAction

    /** User confirmed they want to watch a rewarded ad (called with the current Activity). */
    @Immutable
    data class WatchRewardedAd(val activity: Any) : AdAction

    /** User dismissed the rewarded-ad offer dialog without watching. */
    @Immutable
    data object DismissRemoveAdsOffer : AdAction
}
