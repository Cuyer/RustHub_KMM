package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.repository.notification.MessagingTokenRepository

internal suspend fun registerFetchedMessagingToken(
    token: String,
    repository: MessagingTokenRepository,
    scheduler: MessagingTokenRegistrationScheduler,
): Boolean {
    val registered = repository.registerToken(token)
    if (registered) {
        scheduler.schedule()
    } else {
        scheduler.scheduleRetry()
    }
    return registered
}
