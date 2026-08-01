package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

actual class MessagingRegistrationManager actual constructor(
    private val repository: MessagingRegistrationRepository,
    private val scheduler: MessagingTokenScheduler
) {
    actual suspend fun registerInstallation(installationId: String): Boolean = false
    actual suspend fun currentInstallationId(): String? = null
}
