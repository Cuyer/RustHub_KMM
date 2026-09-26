package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

actual class UserSyncScheduler(private val runner: IosBackgroundWorkRunner) {
    actual fun schedule() {
        runner.enqueue(IosBackgroundWorkKind.USER_SYNC)
    }

    actual fun cancel() {
        runner.cancel(IosBackgroundWorkKind.USER_SYNC)
    }
}
