package pl.cuyer.rusthub.domain.model.ads

const val MIN_INLINE_AD_ORGANIC_ITEMS = 5
const val DEFAULT_INLINE_AD_INTERVAL = 10
const val DEFAULT_INLINE_AD_MAX_COUNT = 2
const val MAX_INLINE_AD_MAX_COUNT = 4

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

internal fun visibleAdSlotState(
    canShow: Boolean,
    slotState: NativeAdSlotState?,
): NativeAdSlotState? {
    return slotState.takeIf { canShow }
}

internal fun hasTerminalInlineAdFailure(
    hasFailed: Boolean,
    isLoading: Boolean,
    hasActiveSlots: Boolean,
): Boolean {
    return hasFailed && !isLoading && !hasActiveSlots
}

internal fun shouldRenderInlineAdSlot(
    canRequest: Boolean,
    hasFailed: Boolean,
    isLoading: Boolean,
    hasActiveSlots: Boolean,
): Boolean {
    // Keep the slot visible when native has failed terminally so that the
    // banner-ad fallback can occupy the reserved space in the feed.
    if (hasTerminalInlineAdFailure(hasFailed = hasFailed, isLoading = isLoading, hasActiveSlots = hasActiveSlots)) {
        return true
    }
    return canRequest || isLoading || hasActiveSlots
}

/**
 * Returns the single inline-ad insertion index for a feed.
 *
 * Kept as a thin delegate over [inlineAdInsertIndices] for callers that still
 * expect a single position. Returns the first index produced by the multi-position
 * helper, or `null` when no ad slot is eligible.
 */
fun inlineAdInsertIndex(
    organicItemCount: Int,
    insertAfter: Int,
): Int? {
    return inlineAdInsertIndices(
        organicItemCount = organicItemCount,
        firstAfter = insertAfter,
        intervalN = 0,
        maxAds = 1,
    ).firstOrNull()
}

/**
 * Returns the indices (relative to the *displayed* list, after ads have been spliced in)
 * at which inline native ads should be inserted.
 *
 * - Requires at least [MIN_INLINE_AD_ORGANIC_ITEMS] organic items.
 * - First ad lands at [firstAfter] (1-based, must be in `1 until organicItemCount`).
 * - Subsequent ads are spaced [intervalN] organic items apart from the previous slot
 *   (so the displayed gap is `intervalN + 1`, accounting for the prior ad row).
 * - Capped by [maxAds]; never produces ads at the trailing edge if it would only
 *   add a single trailing slot with no organic content after it.
 *
 * The returned indices are sorted ascending and account for prior ads having
 * shifted the display positions.
 */
fun inlineAdInsertIndices(
    organicItemCount: Int,
    firstAfter: Int,
    intervalN: Int,
    maxAds: Int,
): List<Int> {
    if (organicItemCount < MIN_INLINE_AD_ORGANIC_ITEMS) return emptyList()
    if (firstAfter !in 1..<organicItemCount) return emptyList()
    if (maxAds <= 0) return emptyList()

    val safeInterval = intervalN.coerceAtLeast(0)
    val indices = ArrayList<Int>(maxAds.coerceAtMost(organicItemCount))
    var organicConsumed = firstAfter
    var displayIndex = firstAfter
    indices += displayIndex

    if (safeInterval == 0) {
        return indices
    }

    while (indices.size < maxAds) {
        organicConsumed += safeInterval
        if (organicConsumed >= organicItemCount) break
        // The next ad sits after [organicConsumed] organic items, but every ad
        // already inserted shifts the display index by +1.
        displayIndex = organicConsumed + indices.size
        indices += displayIndex
    }
    return indices
}
