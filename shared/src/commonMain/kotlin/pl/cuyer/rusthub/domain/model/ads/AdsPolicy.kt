package pl.cuyer.rusthub.domain.model.ads

const val MIN_INLINE_AD_ORGANIC_ITEMS = 8

fun canShowAds(
    cachedUserSubscribed: Boolean,
    placementEnabled: Boolean,
    adsEnabled: Boolean,
    eligibilityState: AdsEligibilityState,
    entitlementState: AdsEntitlementState,
): Boolean {
    return adsEnabled &&
        placementEnabled &&
        entitlementState.isResolved &&
        !entitlementState.isSubscribed &&
        !cachedUserSubscribed &&
        eligibilityState.canRequestAds &&
        eligibilityState.isSdkReady
}

fun inlineAdInsertIndex(
    organicItemCount: Int,
    insertAfter: Int,
): Int? {
    if (organicItemCount < MIN_INLINE_AD_ORGANIC_ITEMS) {
        return null
    }
    if (insertAfter !in 1..<organicItemCount) {
        return null
    }
    return insertAfter
}
