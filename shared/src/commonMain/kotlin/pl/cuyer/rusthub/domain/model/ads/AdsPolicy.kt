package pl.cuyer.rusthub.domain.model.ads

const val MIN_INLINE_AD_ORGANIC_ITEMS = 8

fun canShowAds(
    isSubscribed: Boolean,
    placementEnabled: Boolean,
    adsEnabled: Boolean,
    eligibilityState: AdsEligibilityState,
): Boolean {
    return adsEnabled &&
        placementEnabled &&
        !isSubscribed &&
        eligibilityState.canRequestAds
}

fun inlineAdInsertIndex(
    organicItemCount: Int,
    insertAfter: Int,
): Int? {
    if (organicItemCount < MIN_INLINE_AD_ORGANIC_ITEMS) {
        return null
    }
    if (insertAfter < 1 || insertAfter >= organicItemCount) {
        return null
    }
    return insertAfter
}
