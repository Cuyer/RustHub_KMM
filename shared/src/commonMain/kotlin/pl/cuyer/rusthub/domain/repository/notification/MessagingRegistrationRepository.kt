package pl.cuyer.rusthub.domain.repository.notification

interface MessagingRegistrationRepository {
    suspend fun registerInstallation(installationId: String): Boolean
}
