package pl.cuyer.rusthub.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import androidx.core.net.toUri
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.domain.model.Raid
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
actual class AlarmScheduler(private val context: Context) {

    private fun buildIntent(raid: Raid): Intent =
        Intent(context, RaidAlarmReceiver::class.java).apply {
            // Stable identity: requestCode can be 0 when using unique data URI
            data = "rusthub://raid-alarm/${raid.id}".toUri()
            putExtra(RaidAlarmReceiver.EXTRA_NAME, raid.name)
            // Safe for the schedule()/cancel() pairing: PendingIntent matching
            // uses Intent.filterEquals, which ignores extras.
            putExtra(RaidAlarmReceiver.EXTRA_RAID_ID, raid.id)
        }

    actual fun canScheduleExactAlarms(): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
    }

    actual fun requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= 31) {
            val packageIntent = Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData("package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallbackIntent = Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            runCatching { context.startActivity(packageIntent) }
                .recoverCatching { context.startActivity(fallbackIntent) }
        }
    }

    actual fun schedule(raid: Raid) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val triggerAt = raid.dateTime
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds()

        if (!raid.raidStartReminderEnabled || triggerAt <= System.currentTimeMillis()) {
            // An edit to the past or disabling a reminder must also remove its old alarm.
            cancel(raid)
            return
        }

        val pi = PendingIntent.getBroadcast(
            context,
            0, // identity comes from Intent.data
            buildIntent(raid),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                return
            } catch (_: SecurityException) {
                // OEM permission races must not strand a persisted reminder or crash recovery.
            }
        }
        // Android 14 device restore does not carry exact-alarm access. Keep the reminder
        // armed; its delivery may be delayed until the user grants precise alarm access.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }

    actual fun cancel(raid: Raid) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            0,
            buildIntent(raid), // MUST match schedule() intent (same data URI)
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}
