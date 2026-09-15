package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

actual class SubscriptionSyncScheduler(private val runner: IosBackgroundWorkRunner) {
    /**
     * One queued run sends every pending alert change, so [serverId] only
     * matters on Android, which names its unique work after it.
     */
    actual fun schedule(serverId: Long) {
        runner.enqueue(IosBackgroundWorkKind.SUBSCRIPTION_SYNC)
    }
}
