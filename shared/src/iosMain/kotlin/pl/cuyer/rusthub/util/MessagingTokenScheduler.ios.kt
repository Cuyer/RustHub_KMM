package pl.cuyer.rusthub.util

actual class MessagingTokenScheduler : MessagingTokenRegistrationScheduler {
    actual override fun schedule() { /* no-op */ }
    actual override fun scheduleRetry() { /* no-op */ }
}
