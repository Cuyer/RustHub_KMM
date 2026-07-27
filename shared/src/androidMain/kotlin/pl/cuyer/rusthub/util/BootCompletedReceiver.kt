package pl.cuyer.rusthub.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import pl.cuyer.rusthub.work.RaidAlarmRestoreWorker

/**
 * Restores raid alarms after the two events that drop them.
 *
 * `BOOT_COMPLETED` — Android clears all AlarmManager alarms on reboot.
 * `MY_PACKAGE_REPLACED` — an app update does the same.
 *
 * The work is handed to WorkManager rather than done inline: a receiver has
 * ~10 seconds and no guarantee Koin is initialised, whereas the existing worker
 * factory already resolves dependencies for background work.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        WorkManager
            .getInstance(context)
            .enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<RaidAlarmRestoreWorker>().build()
            )
    }

    private companion object {
        const val WORK_NAME = "raid_alarm_restore"
    }
}
