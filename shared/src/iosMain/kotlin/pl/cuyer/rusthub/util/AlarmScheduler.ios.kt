package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.Raid

actual class AlarmScheduler {
    actual fun canScheduleExactAlarms(): Boolean = true
    actual fun requestExactAlarmPermission() {}
    actual fun schedule(raid: Raid) {}
    actual fun cancel(raid: Raid) {}
}
