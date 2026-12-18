package pl.cuyer.rusthub.presentation.features.auth

import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.util.IntegrityRemediationResult

/**
 * Decides whether a sign-in that failed device verification gets the
 * platform's fix-it dialog, and whether to retry after it. One per screen.
 *
 * The dialog opens only for a failure the platform says it can repair. When
 * it reports the problem fixed, the caller retries once. If that retry fails
 * too, there is no second dialog: Play has already said "fixed", so another
 * dialog would only start a loop, and the screen shows its usual error and
 * Retry instead. Any failure uses up that mark, so a later Retry by the user
 * starts fresh.
 *
 * Takes the remediation as a function, not `IntegrityRemediator` itself, so
 * the rules can be tested without a platform.
 */
class DeviceIntegrityFix(
    private val remediate: suspend (AppCheckUnavailableException) -> IntegrityRemediationResult,
) {
    private var retryingAfterFix = false

    /** Whether the platform fixed what [error] reports, so the caller should retry. */
    suspend fun fix(error: AppCheckUnavailableException): Boolean {
        val isRetryAfterFix = retryingAfterFix
        retryingAfterFix = false
        if (!error.isRemediable || isRetryAfterFix) return false
        retryingAfterFix = remediate(error) == IntegrityRemediationResult.FIXED
        return retryingAfterFix
    }
}
