package pl.cuyer.rusthub.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PresenceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val scheduler = SteamPresenceScheduler(context)
        when (intent?.action) {
            ACTION_STOP_MONITORING -> {
                scheduler.cancelPresenceMonitoring()
                NotificationPresenter(context).cancelPresenceMonitoring()
            }
            else -> {
                scheduler.cancelPresenceMonitoring()
            }
        }
    }

    companion object {
        const val ACTION_SYNC_PRESENCE = "pl.cuyer.rusthub.action.SYNC_PRESENCE_ALARM"
        const val ACTION_STOP_MONITORING = "pl.cuyer.rusthub.action.STOP_PRESENCE_MONITORING"
    }
}
