package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

/**
 * Provides the Firebase Installation ID that identifies this app instance to
 * FCM, and reports it to the backend.
 *
 * FCM registration tokens used to be that identity; both the client
 * (`FirebaseMessaging.getToken`) and the server (`Message.setToken`) deprecated
 * them in favour of Installation IDs.
 */
expect class MessagingRegistrationManager(
    repository: MessagingRegistrationRepository,
    scheduler: MessagingTokenScheduler,
    auth: AuthDataSource,
) {
    suspend fun registerInstallation(installationId: String): Boolean
    suspend fun currentInstallationId(): String?
}

private val registrationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * Registers this installation for the account that has just signed in, without keeping the
 * sign-in waiting: the list needs the account, not push, and Firebase can take seconds here.
 * A failed attempt is retried by the scheduler, and startup registers again on the next launch.
 */
fun MessagingRegistrationManager.registerInBackground() {
    registrationScope.launch {
        try {
            currentInstallationId()
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            CrashReporter.recordException(e)
        }
    }
}
