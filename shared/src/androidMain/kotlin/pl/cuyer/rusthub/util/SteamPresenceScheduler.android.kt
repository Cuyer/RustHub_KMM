package pl.cuyer.rusthub.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.core.content.ContextCompat
import pl.cuyer.rusthub.work.SteamPresenceWorker
import pl.cuyer.rusthub.work.SteamPresenceForegroundService
import java.util.concurrent.TimeUnit

actual class SteamPresenceScheduler(private val context: Context) {
    private val appContext: Context = context.applicationContext

    actual fun schedule() {
        val workManager = WorkManager.getInstance(appContext)
        val shouldSchedule = runCatching {
            workManager.getWorkInfosForUniqueWork(WORK_NAME_PERIODIC)
                .get()
                .none { it.state.isActiveWork() }
        }.getOrDefault(true)
        if (!shouldSchedule) return

        val request = PeriodicWorkRequestBuilder<SteamPresenceWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    actual fun startNow() {
        val request = OneTimeWorkRequestBuilder<SteamPresenceWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    actual fun ensureMonitoringScheduled() {
        schedule()
        startImmediatePresenceCheck()
        scheduleNextPresenceAlarm(force = true)
    }

    actual fun scheduleNextPresenceAlarm() {
        scheduleNextPresenceAlarm(force = false)
    }

    fun scheduleNextPresenceAlarm(force: Boolean): Long? {
        val nowMillis = System.currentTimeMillis()
        val currentNext = prefs().getLong(KEY_NEXT_ALARM_WALL_TIME, 0L)
        if (!force && currentNext > nowMillis + MIN_RESCHEDULE_WINDOW_MILLIS) {
            return currentNext / 1000L
        }

        val nextWallMillis = nowMillis + PRESENCE_MONITORING_INTERVAL_MILLIS
        val nextElapsedMillis = SystemClock.elapsedRealtime() + PRESENCE_MONITORING_INTERVAL_MILLIS
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarmIntent = presenceAlarmPendingIntent(PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return null
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                nextElapsedMillis,
                alarmIntent,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                nextElapsedMillis,
                alarmIntent,
            )
        }
        prefs()
            .edit()
            .putLong(KEY_NEXT_ALARM_WALL_TIME, nextWallMillis)
            .apply()
        return nextWallMillis / 1000L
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
            .edit()
            .putLong(KEY_LAST_CHECK_WALL_TIME, lastCheckEpochSeconds * 1000L)
            .applyNextCheck(nextCheckEpochSeconds)
            .apply()
    }

    actual fun startImmediatePresenceCheck() {
        if (!tryStartForegroundPresenceCheck()) {
            startNow()
        }
    }

    fun tryStartForegroundPresenceCheck(): Boolean {
        return runCatching {
            val intent = Intent(appContext, SteamPresenceForegroundService::class.java)
                .setAction(SteamPresenceForegroundService.ACTION_SYNC_NOW)
            ContextCompat.startForegroundService(appContext, intent)
            true
        }.getOrDefault(false)
    }

    actual fun cancelPresenceMonitoring() {
        cancel()
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        presenceAlarmPendingIntent(PendingIntent.FLAG_NO_CREATE)?.let { alarmManager.cancel(it) }
        prefs()
            .edit()
            .remove(KEY_LAST_CHECK_WALL_TIME)
            .remove(KEY_NEXT_ALARM_WALL_TIME)
            .apply()
        NotificationPresenter(appContext).cancelPresenceMonitoring()
    }

    actual fun cancel() {
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME_PERIODIC)
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME)
    }

    private fun canScheduleExactAlarms(): Boolean {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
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

    private fun prefs() = if (Build.VERSION.SDK_INT >= 24) {
        appContext.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    } else {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun WorkInfo.State.isActiveWork(): Boolean =
        this == WorkInfo.State.ENQUEUED ||
            this == WorkInfo.State.RUNNING ||
            this == WorkInfo.State.BLOCKED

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
        const val PRESENCE_MONITORING_INTERVAL_MILLIS: Long = 15L * 60L * 1000L
        const val PRESENCE_ALARM_REQUEST_CODE: Int = 8801
        private const val WORK_NAME = "steam_presence_sync"
        private const val WORK_NAME_PERIODIC = "steam_presence_sync_periodic"
        private const val PREFS_NAME = "steam_presence_scheduler"
        private const val KEY_LAST_CHECK_WALL_TIME = "last_check_wall_time"
        private const val KEY_NEXT_ALARM_WALL_TIME = "next_alarm_wall_time"
        private const val MIN_RESCHEDULE_WINDOW_MILLIS = 60L * 1000L
    }
}

data class PresenceMonitoringTimes(
    val lastCheckEpochSeconds: Long?,
    val nextCheckEpochSeconds: Long?,
)
