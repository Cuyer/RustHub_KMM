package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException

/** App Attest offers no fix-it dialog, so iOS keeps the error and Retry it shows today. */
actual class IntegrityRemediator {
    actual suspend fun remediate(
        error: AppCheckUnavailableException,
    ): IntegrityRemediationResult = IntegrityRemediationResult.UNAVAILABLE
}
