package pl.cuyer.rusthub.util

/**
 * StoreKit, through the Swift host (ReviewBridge.swift assigns
 * [IosStoreReviewBridge.requestReview] at startup). An unregistered bridge is
 * a skipped prompt, nothing else; StoreKit itself decides whether the sheet
 * appears and never says.
 */
actual class StoreReviewRequester {
    actual suspend fun request() {
        IosStoreReviewBridge.requestReview?.invoke()
    }
}
