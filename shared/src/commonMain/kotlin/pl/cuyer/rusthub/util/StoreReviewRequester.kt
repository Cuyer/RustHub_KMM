package pl.cuyer.rusthub.util

/**
 * The store's own in-app rating prompt, on the platform that requires it.
 *
 * App Store Review Guideline 5.6.1: "Use the provided API to prompt users to
 * review your app; this functionality allows customers to provide an App Store
 * rating and review without the inconvenience of leaving your app, and we will
 * disallow custom review prompts." So on iOS the app-owned
 * [pl.cuyer.rusthub.ui.designsystem.RatingPromptDialog] is never shown; the
 * coordinator hands the ask to StoreKit through here instead. StoreKit reports
 * nothing back (neither whether the sheet appeared nor what was chosen) and
 * caps the sheet at three displays per app per 365 days on its own.
 *
 * Play has no such rule, and its review API was dropped on purpose (its quota
 * showed nothing for most calls and reported nothing either), so the Android
 * actual reports itself unavailable and Android keeps the dialog.
 */
expect class StoreReviewRequester() {
    /** True where the platform's prompt must be used instead of the dialog. */
    val available: Boolean

    /**
     * Ask the platform to show its prompt. Fire-and-forget: the platform
     * decides whether anything appears, and nothing may depend on it.
     */
    fun request()
}
