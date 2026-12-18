package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException

/**
 * Offers the platform's own fix for a device-verification failure.
 *
 * On Android this is Play Integrity's `GET_INTEGRITY` dialog: for an error Play
 * can repair (Play Store or Play services missing or outdated, no Google
 * account, a Play network error) it walks the user through the fix. iOS App
 * Attest has no such dialog, so there it is always [IntegrityRemediationResult.UNAVAILABLE].
 *
 * Only for a screen where the user is waiting on sign-in: the dialog takes
 * over the screen, so nothing running in the background may call this.
 */
expect class IntegrityRemediator {
    suspend fun remediate(error: AppCheckUnavailableException): IntegrityRemediationResult
}

/** Outcome of [IntegrityRemediator.remediate]. */
enum class IntegrityRemediationResult {
    /** Play reports the problem fixed: the next token request should succeed. */
    FIXED,

    /** The user closed the dialog without fixing anything. */
    CANCELLED,

    /**
     * No dialog was shown, or it failed: nothing to fix, the app not in front,
     * or no such dialog on this platform.
     */
    UNAVAILABLE,
}
