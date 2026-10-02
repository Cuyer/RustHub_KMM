package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner

actual class RaidReminderScheduler(private val runner: IosBackgroundWorkRunner) {
    actual fun refresh() {
        runner.enqueue(IosBackgroundWorkKind.RAID_REMINDERS)
    }
}
