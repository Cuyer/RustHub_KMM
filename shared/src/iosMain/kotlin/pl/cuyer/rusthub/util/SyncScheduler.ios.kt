package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

actual class SyncScheduler(private val runner: IosBackgroundWorkRunner) {
    /**
     * One queued run sends every pending bookmark, so [serverId] only matters on
     * Android, which names its unique work after it.
     */
    actual fun schedule(serverId: Long) {
        runner.enqueue(IosBackgroundWorkKind.FAVOURITE_SYNC)
    }
}
