package pl.cuyer.rusthub.domain.model.ads

fun canShowAds(
    cachedUserSubscribed: Boolean,
    eligibilityState: AdsEligibilityState,
    entitlementState: AdsEntitlementState,
): Boolean {
    return entitlementState.isResolved &&
        !entitlementState.isSubscribed &&
        !entitlementState.isTemporarilySuppressed &&
        !cachedUserSubscribed &&
        eligibilityState.canRequestAds &&
        eligibilityState.isSdkReady
}
