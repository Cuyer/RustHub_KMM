package pl.cuyer.rusthub.util

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.koin.android.ext.android.get
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.raid_notification_body
import pl.cuyer.rusthub.raid_notification_title
import pl.cuyer.rusthub.rusthub_notification_icon
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.usecase.GetDueRaidReminderUseCase
import pl.cuyer.rusthub.presentation.di.RustHubApplication

class RaidAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val raidId = intent.getStringExtra(EXTRA_RAID_ID) ?: intent.data?.lastPathSegment ?: return
        val app = context.applicationContext as? RustHubApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_000L) {
                    app.koinReady.await()
                    val raid = app.get<GetDueRaidReminderUseCase>()(raidId) ?: return@withTimeout
                    show(context, raid)
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun show(context: Context, raid: Raid) {
        // Application initializes Koin asynchronously; cold alarm delivery owns its channels.
        NotificationPresenter(context).createDefaultChannels()
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(
            context, NotificationPresenter.DEFAULT_CHANNEL_ID,
        )
            .setSmallIcon(SharedRes.images.rusthub_notification_icon.drawableResId)
            .setContentTitle(SharedRes.strings.raid_notification_title.getString(context))
            .setContentText(context.getString(
                SharedRes.strings.raid_notification_body.resourceId, raid.name,
            ))
            .setContentIntent(raidDetailIntent(context, raid.id))
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Different raids with identical names must not replace one another.
        manager.notify("raid:${raid.id}", 0, notification)
    }

    private fun raidDetailIntent(context: Context, raidId: String): PendingIntent {
        val deepLink = NotificationDeepLink.Raid(raidId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(context.packageName, "pl.cuyer.rusthub.android.MainActivity")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.Builder()
                .scheme(NotificationDeepLink.SCHEME)
                .authority(NotificationDeepLink.HOST)
                .appendEncodedPath(deepLink.path)
                .build()
        }
        return PendingIntent.getActivity(
            context, raidId.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_RAID_ID = "extra_raid_id"
    }
}
