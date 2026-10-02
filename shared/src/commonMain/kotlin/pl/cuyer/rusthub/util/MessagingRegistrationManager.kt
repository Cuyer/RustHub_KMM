package pl.cuyer.rusthub.util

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
