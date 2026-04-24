package pl.cuyer.rusthub.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.work.WorkManager

actual class SteamPresenceScheduler(private val context: Context) {
    private val appContext: Context = context.applicationContext

    actual fun schedule() {
        cancelLegacyPresenceWork()
    }

    actual fun startNow() {
        cancelLegacyPresenceWork()
    }

    actual fun ensureMonitoringScheduled() {
        cancelLegacyPresenceWork()
    }

    actual fun scheduleNextPresenceAlarm() = Unit

    fun scheduleNextPresenceAlarm(force: Boolean): Long? {
        cancelLegacyPresenceAlarm()
        clearMonitoringTimes()
        return null
    }

    fun getPresenceMonitoringTimes(): PresenceMonitoringTimes {
        val prefs = prefs()
        return PresenceMonitoringTimes(
            lastCheckEpochSeconds = prefs.getLongOrNull(KEY_LAST_CHECK_WALL_TIME)?.toEpochSeconds(),
            nextCheckEpochSeconds = prefs.getLongOrNull(KEY_NEXT_ALARM_WALL_TIME)?.toEpochSeconds(),
        )
    }

    fun recordPresenceMonitoringCheck(
        lastCheckEpochSeconds: Long,
        nextCheckEpochSeconds: Long?,
    ) {
        prefs()
            .edit {
                putLong(KEY_LAST_CHECK_WALL_TIME, lastCheckEpochSeconds * 1000L)
                    .applyNextCheck(nextCheckEpochSeconds)
            }
    }

    actual fun startImmediatePresenceCheck() {
        cancelLegacyPresenceWork()
    }

    fun tryStartForegroundPresenceCheck(): Boolean {
        cancelLegacyPresenceWork()
        return false
    }

    actual fun cancelPresenceMonitoring() {
        cancel()
        cancelLegacyPresenceAlarm()
        clearMonitoringTimes()
        NotificationPresenter(appContext).cancelPresenceMonitoring()
    }

    actual fun cancel() {
        cancelLegacyPresenceWork()
    }

    private fun cancelLegacyPresenceWork() {
        runCatching {
            val workManager = WorkManager.getInstance(appContext)
            workManager.cancelUniqueWork(WORK_NAME_PERIODIC)
            workManager.cancelUniqueWork(WORK_NAME)
        }
    }

    private fun cancelLegacyPresenceAlarm() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        presenceAlarmPendingIntent(PendingIntent.FLAG_NO_CREATE)?.let { alarmManager.cancel(it) }
    }

    private fun clearMonitoringTimes() {
        prefs()
            .edit {
                remove(KEY_LAST_CHECK_WALL_TIME)
                    .remove(KEY_NEXT_ALARM_WALL_TIME)
            }
    }

    private fun presenceAlarmPendingIntent(flags: Int): PendingIntent? {
        return PendingIntent.getBroadcast(
            appContext,
            PRESENCE_ALARM_REQUEST_CODE,
            Intent(appContext, PresenceAlarmReceiver::class.java)
                .setAction(PresenceAlarmReceiver.ACTION_SYNC_PRESENCE),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun prefs() =
        appContext.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun android.content.SharedPreferences.getLongOrNull(key: String): Long? =
        getLong(key, 0L).takeIf { it > 0L }

    private fun Long.toEpochSeconds(): Long = this / 1000L

    private fun android.content.SharedPreferences.Editor.applyNextCheck(
        nextCheckEpochSeconds: Long?,
    ): android.content.SharedPreferences.Editor {
        return if (nextCheckEpochSeconds != null) {
            putLong(KEY_NEXT_ALARM_WALL_TIME, nextCheckEpochSeconds * 1000L)
        } else {
            remove(KEY_NEXT_ALARM_WALL_TIME)
        }
    }

    companion object {
        const val PRESENCE_ALARM_REQUEST_CODE: Int = 8801
        private const val WORK_NAME = "steam_presence_sync"
        private const val WORK_NAME_PERIODIC = "steam_presence_sync_periodic"
        private const val PREFS_NAME = "steam_presence_scheduler"
        private const val KEY_LAST_CHECK_WALL_TIME = "last_check_wall_time"
        private const val KEY_NEXT_ALARM_WALL_TIME = "next_alarm_wall_time"
    }
}

data class PresenceMonitoringTimes(
    val lastCheckEpochSeconds: Long?,
    val nextCheckEpochSeconds: Long?,
)
