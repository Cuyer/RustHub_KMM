package pl.cuyer.rusthub.util

/**
 * Play's in-app review API is deliberately not used (see the expect), so
 * Android reports no platform prompt and the coordinator shows the dialog.
 */
actual class StoreReviewRequester actual constructor() {
    actual val available: Boolean = false

    actual fun request() = Unit
}
