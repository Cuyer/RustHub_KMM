package pl.cuyer.rusthub.util

/**
 * StoreKit, through the Swift host (ReviewBridge.swift assigns
 * [IosStoreReviewBridge.requestReview] at startup). An unregistered bridge is
 * a skipped prompt, nothing else; StoreKit itself decides whether the sheet
 * appears and never says.
 */
actual class StoreReviewRequester {
    actual suspend fun request() {
        // A screenshot run must never get the StoreKit rating sheet over its
        // journey; it landed on the monuments list of the 2026-09-02 pass.
        if (AutomationFlags.isAutomatedRun()) return
        IosStoreReviewBridge.requestReview?.invoke()
    }
}
