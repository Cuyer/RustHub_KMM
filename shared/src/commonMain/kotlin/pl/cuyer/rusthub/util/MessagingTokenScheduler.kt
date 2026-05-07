package pl.cuyer.rusthub.util

/** Schedules periodic token refresh. */
interface MessagingTokenRegistrationScheduler {
    fun schedule()
    fun scheduleRetry()
}

/** Schedules periodic token refresh and immediate retry work. */
expect class MessagingTokenScheduler : MessagingTokenRegistrationScheduler {
    override fun schedule()
    override fun scheduleRetry()
}
