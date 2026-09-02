package pl.cuyer.rusthub.util

actual class StoreReviewRequester actual constructor() {
    /**
     * Always true on iOS, whether or not the Swift host has registered the
     * bridge: an unregistered bridge must degrade to no prompt at all, never
     * to the app-owned dialog Guideline 5.6.1 disallows.
     */
    actual val available: Boolean = true

    actual fun request() {
        IosStoreReviewBridge.requestReview?.invoke()
    }
}
