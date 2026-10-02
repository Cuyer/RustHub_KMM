package pl.cuyer.rusthub.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import pl.cuyer.rusthub.work.RaidAlarmRestoreWorker

actual class RaidReminderScheduler(private val context: Context) {
    actual fun refresh() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RaidAlarmRestoreWorker>()
                .setInputData(workDataOf(RaidAlarmRestoreWorker.REFRESH_REMOTE to true))
                .setConstraints(Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }

    /** Local re-arming is separate so reboot recovery also works in airplane mode. */
    fun restoreLocal() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            LOCAL_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<RaidAlarmRestoreWorker>().build(),
        )
    }

    companion object {
        const val LOCAL_WORK_NAME = "raid_alarm_restore"
        const val SYNC_WORK_NAME = "raid_reminder_sync"
    }
}
