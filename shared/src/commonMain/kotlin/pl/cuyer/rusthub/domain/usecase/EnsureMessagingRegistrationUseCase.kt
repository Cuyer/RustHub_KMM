package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.util.MessagingRegistrationManager

class EnsureMessagingRegistrationUseCase(
    private val registrationManager: MessagingRegistrationManager,
) {
    suspend operator fun invoke(): Boolean = registrationManager.currentInstallationId() != null
}
