package pl.cuyer.rusthub.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Context.NOTIFICATION_SERVICE
import android.content.Intent
import androidx.core.app.NotificationCompat
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import kotlin.random.Random
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
actual class NotificationPresenter(private val context: Context) {
    actual fun show(name: String, type: NotificationType, timestamp: String) {
        buildNotification(type, name, timestamp)
    }

    actual fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
    ) {
        rusthubNotificationManager().notify(
            (type.name + raidName + playerNames.joinToString()).hashCode(),
            presenceNotificationBuilder(raidName, playerNames, type, presenceSummary).build()
        )
    }

    fun createDefaultChannels() {
        createDefaultChannel()
        createPresenceMonitoringChannel()
        NotificationType.entries.forEach { type ->
            createNotificationChannel(type, NotificationManager.IMPORTANCE_DEFAULT)
        }
    }

    fun showPresenceMonitoring(
        lastCheckEpochSeconds: Long? = null,
        nextCheckEpochSeconds: Long? = null,
    ) {
        rusthubNotificationManager().notify(
            PRESENCE_MONITORING_NOTIFICATION_ID,
            presenceMonitoringNotification(lastCheckEpochSeconds, nextCheckEpochSeconds)
        )
    }

    fun cancelPresenceMonitoring() {
        rusthubNotificationManager().cancel(PRESENCE_MONITORING_NOTIFICATION_ID)
    }

    fun presenceMonitoringNotification(
        lastCheckEpochSeconds: Long? = null,
        nextCheckEpochSeconds: Long? = null,
    ): Notification {
        return NotificationCompat.Builder(context, PRESENCE_MONITORING_CHANNEL_ID)
            .setSmallIcon(getImageByFileName("rusthub_notification_icon").drawableResId)
            .setContentTitle(
                SharedRes.strings.raid_presence_monitoring_title.getString(context)
            )
            .setContentText(createPresenceMonitoringBody(lastCheckEpochSeconds, nextCheckEpochSeconds))
            .setContentIntent(createPendingIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(
                getImageByFileName("rusthub_notification_icon").drawableResId,
                SharedRes.strings.raid_presence_monitoring_stop.getString(context),
                createStopMonitoringPendingIntent(),
            )
            .build()
    }

    private fun createDefaultChannel() {
        with(rusthubNotificationManager()) {
            this.createNotificationChannel(
                NotificationChannel(
                    DEFAULT_CHANNEL_ID,
                    SharedRes.strings.notification_channel_name.getString(context),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description =
                        SharedRes.strings.notification_channel_description.getString(context)
                }
            )
        }
    }

    private fun createPresenceMonitoringChannel() {
        with(rusthubNotificationManager()) {
            this.createNotificationChannel(
                NotificationChannel(
                    PRESENCE_MONITORING_CHANNEL_ID,
                    SharedRes.strings.raid_presence_monitoring_channel_name.getString(context),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description =
                        SharedRes.strings.raid_presence_monitoring_channel_description
                            .getString(context)
                    setShowBadge(false)
                }
            )
        }
    }

    private fun buildNotification(type: NotificationType, name: String, timestamp: String) {
        rusthubNotificationManager().notify(
            (type.name + name + timestamp).hashCode(),
            notificationBuilder(type, name, timestamp).build()
        )
    }

    private fun notificationBuilder(
        type: NotificationType,
        name: String,
        timestamp: String
    ): NotificationCompat.Builder {
        return NotificationCompat.Builder(context, channelId(type))
            .setSmallIcon(getImageByFileName("rusthub_notification_icon").drawableResId)
            .setContentTitle(createTitle(type))
            .setContentText(createBody(name, type, timestamp))
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
    }

    private fun presenceNotificationBuilder(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
    ): NotificationCompat.Builder {
        val body = createPresenceBody(raidName, playerNames, type, presenceSummary)
        return NotificationCompat.Builder(context, channelId(type))
            .setSmallIcon(getImageByFileName("rusthub_notification_icon").drawableResId)
            .setContentTitle(createTitle(type))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createPendingIntent())
            .setAutoCancel(true)
    }

    private fun createNotificationChannel(type: NotificationType, importance: Int) {
        with(rusthubNotificationManager()) {
            val channelId = channelId(type)
            val channelName = channelName(type)
            val description = channelDescription(type)
            this.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    channelName,
                    importance
                ).apply {
                    this.description = description
                }
            )
        }
    }

    private fun createBody(name: String, type: NotificationType, timestamp: String): String {
        return when (type) {
            NotificationType.MapWipe -> {
                val localTime = parseAndFormatWipeTime(timestamp)
                context.getString(
                    SharedRes.strings.map_wipe_notification_body.resourceId,
                    name,
                    localTime
                )
            }

            NotificationType.Wipe -> {
                val localTime = parseAndFormatWipeTime(timestamp)
                context.getString(
                    SharedRes.strings.wipe_notification_body.resourceId,
                    name,
                    localTime
                )
            }
            NotificationType.RaidPresenceOnline,
            NotificationType.RaidPresenceOffline -> ""
        }
    }

    private fun createPresenceBody(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
    ): String {
        val body = when (type) {
            NotificationType.RaidPresenceOnline -> {
                if (playerNames.size == 1) {
                    context.getString(
                        SharedRes.strings.raid_presence_online_notification_body_single.resourceId,
                        playerNames.first(),
                        raidName,
                    )
                } else {
                    context.getString(
                        SharedRes.strings.raid_presence_online_notification_body_multiple.resourceId,
                        playerNames.size,
                        raidName,
                    )
                }
            }
            NotificationType.RaidPresenceOffline -> {
                if (playerNames.size == 1) {
                    context.getString(
                        SharedRes.strings.raid_presence_offline_notification_body_single.resourceId,
                        playerNames.first(),
                        raidName,
                    )
                } else {
                    context.getString(
                        SharedRes.strings.raid_presence_offline_notification_body_multiple.resourceId,
                        playerNames.size,
                        raidName,
                    )
                }
            }
            NotificationType.MapWipe,
            NotificationType.Wipe -> ""
        }
        val summary = context.getString(
            SharedRes.strings.raid_presence_notification_status_summary.resourceId,
            presenceSummary.onlineCount,
            presenceSummary.offlineCount,
            presenceSummary.totalCount,
        )
        return if (body.isBlank()) summary else "$body $summary"
    }

    private fun createPresenceMonitoringBody(
        lastCheckEpochSeconds: Long?,
        nextCheckEpochSeconds: Long?,
    ): String {
        return if (lastCheckEpochSeconds != null && nextCheckEpochSeconds != null) {
            context.getString(
                SharedRes.strings.raid_presence_monitoring_body_with_times.resourceId,
                formatEpochTime(lastCheckEpochSeconds),
                formatEpochTime(nextCheckEpochSeconds),
            )
        } else {
            SharedRes.strings.raid_presence_monitoring_body.getString(context)
        }
    }

    fun parseAndFormatWipeTime(wipeTimeString: String): String {
        val instant = Instant.parse(wipeTimeString)
        val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        return "%02d:%02d".format(localDateTime.hour, localDateTime.minute)
    }

    private fun formatEpochTime(epochSeconds: Long): String {
        val localDateTime = Instant.fromEpochSeconds(epochSeconds)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        return "%02d:%02d".format(localDateTime.hour, localDateTime.minute)
    }

    private fun createTitle(type: NotificationType): String = when (type) {
        NotificationType.MapWipe -> SharedRes.strings.map_wipe_notification_title.getString(context)
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_title.getString(context)
        NotificationType.RaidPresenceOnline ->
            SharedRes.strings.raid_presence_online_notification_title.getString(context)
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_offline_notification_title.getString(context)
    }

    private fun channelDescription(type: NotificationType): String = when (type) {
        NotificationType.MapWipe -> SharedRes.strings.map_wipe_notification_channel_description.getString(context)
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_channel_description.getString(context)
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_notification_channel_description.getString(context)
    }

    private fun channelName(type: NotificationType): String = when (type) {
        NotificationType.MapWipe -> SharedRes.strings.map_wipe_notification_channel_name.getString(context)
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_channel_name.getString(context)
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_notification_channel_name.getString(context)
    }

    private fun channelId(type: NotificationType): String = when (type) {
        NotificationType.MapWipe -> NotificationType.MapWipe.name
        NotificationType.Wipe -> NotificationType.Wipe.name
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline -> RAID_PRESENCE_CHANNEL_ID
    }

    private fun rusthubNotificationManager(): NotificationManager =
        context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    private fun createPendingIntent(): PendingIntent {
        val packageName = context.packageName
        val intent = Intent().apply {
            component = ComponentName(
                packageName,
                "pl.cuyer.rusthub.android.MainActivity"
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context,
            Random.nextInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createStopMonitoringPendingIntent(): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            PRESENCE_MONITORING_STOP_REQUEST_CODE,
            Intent(context, PresenceAlarmReceiver::class.java)
                .setAction(PresenceAlarmReceiver.ACTION_STOP_MONITORING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val DEFAULT_CHANNEL_ID = "notification_channel_name"
        const val PRESENCE_MONITORING_NOTIFICATION_ID = 8802
        private const val RAID_PRESENCE_CHANNEL_ID = "raid_presence_alerts"
        private const val PRESENCE_MONITORING_CHANNEL_ID = "presence_monitoring"
        private const val PRESENCE_MONITORING_STOP_REQUEST_CODE = 8803
    }
}
