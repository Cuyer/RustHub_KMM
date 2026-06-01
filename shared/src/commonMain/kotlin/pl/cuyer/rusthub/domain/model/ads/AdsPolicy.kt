package pl.cuyer.rusthub.domain.model.ads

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
        !entitlementState.isTemporarilySuppressed &&
        !cachedUserSubscribed &&
        eligibilityState.canRequestAds &&
        eligibilityState.isSdkReady
}
