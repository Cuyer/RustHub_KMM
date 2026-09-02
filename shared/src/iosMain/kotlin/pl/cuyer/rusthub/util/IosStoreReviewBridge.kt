package pl.cuyer.rusthub.util

/**
 * Seam to StoreKit's `AppStore.requestReview(in:)`, which only the Swift host
 * can call (ReviewBridge.swift assigns this at startup). Mirrors the pattern
 * of IosMessagingBridge / IosAdsBridge.
 */
object IosStoreReviewBridge {
    /** Fire-and-forget; StoreKit decides whether a sheet appears. */
    var requestReview: (() -> Unit)? = null
}
