package pl.cuyer.rusthub.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PresenceRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val scheduler = SteamPresenceScheduler(context)
        when (intent?.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                scheduler.scheduleNextPresenceAlarm(force = true)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                scheduler.schedule()
                scheduler.scheduleNextPresenceAlarm(force = true)
            }
        }
    }

    private companion object {
        const val ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}
