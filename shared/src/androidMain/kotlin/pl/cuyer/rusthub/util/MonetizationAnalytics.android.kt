package pl.cuyer.rusthub.util

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

actual class MonetizationAnalytics actual constructor() : KoinComponent {
    private val firebaseAnalytics: FirebaseAnalytics
        get() = get()

    actual fun logAdsConsentUpdated(
        source: String,
        canRequestAds: Boolean,
        isPrivacyOptionsRequired: Boolean,
    ) {
        firebaseAnalytics.logEvent(
            "ads_consent_updated",
            bundleOf(
                "source" to source,
                "can_request_ads" to canRequestAds.toLongFlag(),
                "privacy_options_required" to isPrivacyOptionsRequired.toLongFlag(),
            ),
        )
    }

    actual fun logAdLoadResult(
        placement: AdPlacement,
        result: String,
    ) {
        firebaseAnalytics.logEvent(
            "ad_load_result",
            bundleOf(
                "placement" to placement.analyticsName,
                "result" to result,
            ),
        )
    }

    actual fun logAdImpression(placement: AdPlacement) {
        firebaseAnalytics.logEvent(
            "ad_impression",
            bundleOf("placement" to placement.analyticsName),
        )
    }

    actual fun logAdClick(placement: AdPlacement) {
        firebaseAnalytics.logEvent(
            "ad_click",
            bundleOf("placement" to placement.analyticsName),
        )
    }

    actual fun logAdPaid(
        placement: AdPlacement,
        valueMicros: Long,
        currencyCode: String,
    ) {
        firebaseAnalytics.logEvent(
            "ad_paid",
            bundleOf(
                "placement" to placement.analyticsName,
                "value_micros" to valueMicros,
                "currency_code" to currencyCode,
            ),
        )
    }

    actual fun logSubscriptionScreenView(source: String) {
        firebaseAnalytics.logEvent(
            "subscription_screen_view",
            bundleOf("source" to source),
        )
    }

    actual fun logSubscriptionPurchaseStarted(
        plan: SubscriptionPlan,
        source: String,
    ) {
        firebaseAnalytics.logEvent(
            "subscription_purchase_started",
            bundleOf(
                "plan" to plan.name.lowercase(),
                "source" to source,
            ),
        )
    }

    actual fun logSubscriptionPurchaseCompleted(
        plan: SubscriptionPlan,
        source: String,
    ) {
        firebaseAnalytics.logEvent(
            "subscription_purchase_completed",
            bundleOf(
                "plan" to plan.name.lowercase(),
                "source" to source,
            ),
        )
    }

    actual fun logRewardedAdLoaded() {
        firebaseAnalytics.logEvent("rewarded_ad_loaded", null)
    }

    actual fun logRewardedAdFailedToLoad(reason: String) {
        firebaseAnalytics.logEvent(
            "rewarded_ad_failed_to_load",
            bundleOf("reason" to reason.take(100)),
        )
    }

    actual fun logRewardedAdShown() {
        firebaseAnalytics.logEvent("rewarded_ad_shown", null)
    }

    actual fun logRewardedAdDismissed() {
        firebaseAnalytics.logEvent("rewarded_ad_dismissed", null)
    }

    actual fun logRewardedAdEarned(suppressionDurationMs: Long) {
        firebaseAnalytics.logEvent(
            "rewarded_ad_earned",
            bundleOf("suppression_duration_ms" to suppressionDurationMs),
        )
    }

    private fun bundleOf(vararg pairs: Pair<String, Any>): Bundle {
        return Bundle().apply {
            pairs.forEach { (key, value) ->
                when (value) {
                    is String -> putString(key, value)
                    is Long -> putLong(key, value)
                }
            }
        }
    }
}

private fun Boolean.toLongFlag(): Long = if (this) 1L else 0L
