package pl.cuyer.rusthub.util

/**
 * The store's own in-app rating prompt, on both platforms.
 *
 * iOS: App Store Review Guideline 5.6.1 ("Use the provided API to prompt users
 * to review your app ... we will disallow custom review prompts") — StoreKit's
 * `AppStore.requestReview(in:)`, through the Swift host.
 *
 * Android: Google Play's In-App Review API (review-ktx 2.0.2). Play's guidance,
 * read 2026-09-02: the card is shown as-is and only when Play's own quota
 * allows, "do not assume that calling this method will always display the
 * review dialog", never ask the user a question before or while presenting it,
 * and "do not inform the user or change your app's normal user flow" on an
 * error. A user-facing button must NOT trigger the API — Play says to send
 * that user to the store page instead — which is why the Settings "Rate the
 * app" row keeps [StoreNavigator.openStore] and only the coordinator's earned
 * moment reaches here.
 *
 * Neither store reports whether the prompt appeared or what was chosen, so
 * [request] is fire-and-forget by contract: the caller spends its goodwill
 * count and starts its cooldown on the ask itself. The app-owned rating dialog
 * that stood in for both stores' prompts (2026-07-29 to 2026-09-02) is gone; a
 * permanent opt-out it recorded is still honoured by the coordinator.
 */
expect class StoreReviewRequester {
    /**
     * Ask the platform to show its prompt. Returns once the flow has finished
     * or was refused; the platform decides whether anything appeared.
     */
    suspend fun request()
}
