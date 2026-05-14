package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

actual class MonetizationAnalytics actual constructor() {
    actual fun logAdsConsentUpdated(
        source: String,
        canRequestAds: Boolean,
        isPrivacyOptionsRequired: Boolean,
    ) = Unit

    actual fun logAdLoadResult(
        placement: AdPlacement,
        result: String,
    ) = Unit

    actual fun logAdImpression(placement: AdPlacement) = Unit
    actual fun logAdClick(placement: AdPlacement) = Unit
    actual fun logAdPaid(
        placement: AdPlacement,
        valueMicros: Long,
        currencyCode: String,
    ) = Unit
    actual fun logSubscriptionScreenView(source: String) = Unit

    actual fun logSubscriptionPurchaseStarted(
        plan: SubscriptionPlan,
        source: String,
    ) = Unit

    actual fun logSubscriptionPurchaseCompleted(
        plan: SubscriptionPlan,
        source: String,
    ) = Unit

    actual fun logRewardedAdLoaded() = Unit
    actual fun logRewardedAdFailedToLoad(reason: String) = Unit
    actual fun logRewardedAdShown() = Unit
    actual fun logRewardedAdDismissed() = Unit
    actual fun logRewardedAdEarned(suppressionDurationMs: Long) = Unit
}
