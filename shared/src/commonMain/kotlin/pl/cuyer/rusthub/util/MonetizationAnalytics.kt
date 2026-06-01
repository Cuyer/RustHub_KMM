package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

expect class MonetizationAnalytics() {
    fun logAdsConsentUpdated(
        source: String,
        canRequestAds: Boolean,
        isPrivacyOptionsRequired: Boolean,
    )

    fun logAdLoadResult(
        placement: AdPlacement,
        result: String,
    )

    fun logAdImpression(placement: AdPlacement)
    fun logAdClick(placement: AdPlacement)
    fun logAdPaid(
        placement: AdPlacement,
        valueMicros: Long,
        currencyCode: String,
    )

    fun logSubscriptionScreenView(source: String)

    fun logSubscriptionPurchaseStarted(
        plan: SubscriptionPlan,
        source: String,
    )

    fun logSubscriptionPurchaseCompleted(
        plan: SubscriptionPlan,
        source: String,
    )

    // Rewarded-ad-for-suppression events
    fun logRewardedAdLoaded()
    fun logRewardedAdFailedToLoad(reason: String)
    fun logRewardedAdShown()
    fun logRewardedAdDismissed()
    fun logRewardedAdEarned(suppressionDurationMs: Long)
}
