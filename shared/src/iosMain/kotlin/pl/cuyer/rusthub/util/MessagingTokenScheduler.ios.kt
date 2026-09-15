package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

actual class MessagingTokenScheduler(
    private val runner: IosBackgroundWorkRunner,
) : MessagingTokenRegistrationScheduler {
    /** The 30-day re-check; arming it again keeps the schedule already running. */
    actual override fun schedule() {
        runner.armPeriodic(IosBackgroundWorkKind.MESSAGING_REGISTRATION)
    }

    /** A retry now, then with backoff; a retry already queued is kept. */
    actual override fun scheduleRetry() {
        runner.enqueue(IosBackgroundWorkKind.MESSAGING_REGISTRATION)
    }
}
