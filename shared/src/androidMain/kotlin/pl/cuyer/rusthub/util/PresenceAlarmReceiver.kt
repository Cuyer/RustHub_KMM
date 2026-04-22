package pl.cuyer.rusthub.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import pl.cuyer.rusthub.work.SteamPresenceForegroundService

class PresenceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val scheduler = SteamPresenceScheduler(context)
        when (intent?.action) {
            ACTION_STOP_MONITORING -> {
                scheduler.schedule()
                scheduler.scheduleNextPresenceAlarm()
                NotificationPresenter(context).cancelPresenceMonitoring()
                context.stopService(Intent(context, SteamPresenceForegroundService::class.java))
            }
            else -> {
                scheduler.scheduleNextPresenceAlarm(force = true)
                if (!scheduler.tryStartForegroundPresenceCheck()) {
                    scheduler.startNow()
                }
            }
        }
    }

    companion object {
        const val ACTION_SYNC_PRESENCE = "pl.cuyer.rusthub.action.SYNC_PRESENCE_ALARM"
        const val ACTION_STOP_MONITORING = "pl.cuyer.rusthub.action.STOP_PRESENCE_MONITORING"
    }
}
