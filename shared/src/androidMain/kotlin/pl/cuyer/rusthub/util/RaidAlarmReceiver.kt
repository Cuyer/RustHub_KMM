package pl.cuyer.rusthub.util

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.NotificationDeepLink

class RaidAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra(EXTRA_NAME) ?: return
        // Falls back to the alarm's identity URI for alarms scheduled by an
        // older build, which predate EXTRA_RAID_ID.
        val raidId = intent.getStringExtra(EXTRA_RAID_ID)
            ?: intent.data?.lastPathSegment

        val notification = NotificationCompat.Builder(context, NotificationPresenter.DEFAULT_CHANNEL_ID)
            .setSmallIcon(getImageByFileName("rusthub_notification_icon").drawableResId)
            .setContentTitle(SharedRes.strings.raid_notification_title.getString(context))
            .setContentText(context.getString(SharedRes.strings.raid_notification_body.resourceId, name))
            .apply {
                raidId?.let { setContentIntent(raidDetailIntent(context, it)) }
            }
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(name.hashCode(), notification)
    }

    /**
     * Opens the raid's detail screen. Previously this notification had no
     * content intent at all, so tapping it did nothing.
     */
    private fun raidDetailIntent(context: Context, raidId: String): PendingIntent {
        val deepLink = NotificationDeepLink.Raid(raidId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(
                context.packageName,
                "pl.cuyer.rusthub.android.MainActivity"
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.Builder()
                .scheme(NotificationDeepLink.SCHEME)
                .authority(NotificationDeepLink.HOST)
                .appendEncodedPath(deepLink.path)
                .build()
        }
        return PendingIntent.getActivity(
            context,
            raidId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_RAID_ID = "extra_raid_id"
    }
}
