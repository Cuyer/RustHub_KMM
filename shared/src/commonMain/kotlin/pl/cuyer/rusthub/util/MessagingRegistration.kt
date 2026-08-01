package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

internal suspend fun registerFetchedInstallationId(
    installationId: String,
    repository: MessagingRegistrationRepository,
    scheduler: MessagingTokenRegistrationScheduler,
): Boolean {
    val registered = repository.registerInstallation(installationId)
    if (registered) {
        scheduler.schedule()
    } else {
        scheduler.scheduleRetry()
    }
    return registered
}
