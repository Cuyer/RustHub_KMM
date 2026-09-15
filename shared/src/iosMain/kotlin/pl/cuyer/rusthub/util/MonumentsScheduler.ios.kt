package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

/**
 * Queues [pl.cuyer.rusthub.data.sync.background.MonumentsSyncWork] with Android's
 * semantics: [startNow] replaces a queued or running sync, [schedule] keeps a
 * 7-day repeat.
 *
 * This used to run the sync inline, with no repeat and no retry. A sync the
 * process died in left PENDING stored, and once the catalogue was cached nothing
 * ran it again, so the tab sat on its skeleton until a pull to refresh. The
 * queue now outlives the process and retries, and a leftover PENDING is queued
 * again at launch.
 */
actual class MonumentsScheduler(private val runner: IosBackgroundWorkRunner) {
    actual fun schedule() {
        runner.armPeriodic(IosBackgroundWorkKind.MONUMENTS_SYNC)
    }

    actual fun startNow() {
        runner.enqueue(IosBackgroundWorkKind.MONUMENTS_SYNC)
    }
}
