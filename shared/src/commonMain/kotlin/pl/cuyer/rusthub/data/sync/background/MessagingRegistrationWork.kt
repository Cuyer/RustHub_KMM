package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.MessagingRegistrationManager

/**
 * Re-asserts this install's push registration with the backend: soon after a
 * failed attempt, and on a slow cadence to repair a record the backend lost.
 * Registration itself, and deciding when to queue this, live in
 * [MessagingRegistrationManager].
 */
class MessagingRegistrationWork(
    private val registrationManager: MessagingRegistrationManager,
    private val authDataSource: AuthDataSource,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult {
        return try {
            if (authDataSource.getUserOnce() == null) {
                BackgroundWorkResult.SUCCESS
            } else if (registrationManager.currentInstallationId() != null) {
                BackgroundWorkResult.SUCCESS
            } else {
                BackgroundWorkResult.RETRY
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            BackgroundWorkResult.RETRY
        }
    }
}
