package pl.cuyer.rusthub.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Context.NOTIFICATION_SERVICE
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.force_wipe_notification_body
import pl.cuyer.rusthub.force_wipe_notification_channel_name
import pl.cuyer.rusthub.force_wipe_notification_title
import pl.cuyer.rusthub.force_wipe_reminders_support
import pl.cuyer.rusthub.notification_channel_description
import pl.cuyer.rusthub.notification_channel_name
import pl.cuyer.rusthub.raid_presence_notification_channel_description
import pl.cuyer.rusthub.raid_presence_notification_channel_name
import pl.cuyer.rusthub.raid_presence_notification_status_summary
import pl.cuyer.rusthub.raid_presence_offline_notification_body_multiple
import pl.cuyer.rusthub.raid_presence_offline_notification_body_single
import pl.cuyer.rusthub.raid_presence_offline_notification_title
import pl.cuyer.rusthub.raid_presence_online_notification_body_multiple
import pl.cuyer.rusthub.raid_presence_online_notification_body_single
import pl.cuyer.rusthub.raid_presence_online_notification_title
import pl.cuyer.rusthub.rusthub_notification_icon
import pl.cuyer.rusthub.wipe_notification_body
import pl.cuyer.rusthub.wipe_notification_channel_description
import pl.cuyer.rusthub.wipe_notification_channel_name
import pl.cuyer.rusthub.wipe_notification_title
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
actual class NotificationPresenter(private val context: Context) {
    actual fun show(
        name: String,
        type: NotificationType,
        timestamp: String,
        deepLink: NotificationDeepLink?,
    ) {
        buildNotification(type, name, timestamp, deepLink)
    }

    actual fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
        deepLink: NotificationDeepLink?,
    ) {
        rusthubNotificationManager().notify(
            (type.name + raidName + playerNames.joinToString()).hashCode(),
            presenceNotificationBuilder(
                raidName, playerNames, type, presenceSummary, deepLink
            ).build()
        )
    }

    fun createDefaultChannels() {
        createDefaultChannel()
        NotificationType.entries.forEach { type ->
            createNotificationChannel(type, NotificationManager.IMPORTANCE_DEFAULT)
        }
        deleteRetiredChannels()
    }

    /**
     * Drops channels for notification types we no longer send.
     *
     * Dropping the enum constant stops us *creating* the channel on new
     * installs, but Android keeps a channel until the app deletes it or is
     * uninstalled — so upgrading users would otherwise keep a dead "Map wipe
     * notifications" toggle in system settings forever. Deleting an id that
     * isn't there is a no-op, so this is safe to run on every launch.
     */
    private fun deleteRetiredChannels() {
        with(rusthubNotificationManager()) {
            RETIRED_CHANNEL_IDS.forEach { deleteNotificationChannel(it) }
        }
    }

    fun cancelPresenceMonitoring() {
        rusthubNotificationManager().cancel(PRESENCE_MONITORING_NOTIFICATION_ID)
    }

    /**
     * Whether a notification of [type] can reach the screen at all.
     *
     * `notify()` does not fail when it cannot: with the app's notifications off
     * (on Android 13+ that includes POST_NOTIFICATIONS never granted) or the
     * type's channel blocked, the post is dropped and nothing tells the caller.
     * [createDefaultChannels] is expected to have run; a channel that does not
     * exist drops the post just the same.
     */
    fun canDisplay(type: NotificationType): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(channelId(type)) ?: return false
        return channel.importance != NotificationManager.IMPORTANCE_NONE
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

    private fun buildNotification(
        type: NotificationType,
        name: String,
        timestamp: String,
        deepLink: NotificationDeepLink?,
    ) {
        rusthubNotificationManager().notify(
            (type.name + name + timestamp).hashCode(),
            notificationBuilder(type, name, timestamp, deepLink).build()
        )
    }

    private fun notificationBuilder(
        type: NotificationType,
        name: String,
        timestamp: String,
        deepLink: NotificationDeepLink?,
    ): NotificationCompat.Builder {
        return NotificationCompat.Builder(context, channelId(type))
            .setSmallIcon(SharedRes.images.rusthub_notification_icon.drawableResId)
            .setContentTitle(createTitle(type))
            .setContentText(createBody(name, type, timestamp))
            .setContentIntent(createPendingIntent(type, deepLink))
            .setAutoCancel(true)
    }

    private fun presenceNotificationBuilder(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
        deepLink: NotificationDeepLink?,
    ): NotificationCompat.Builder {
        val body = createPresenceBody(raidName, playerNames, type, presenceSummary)
        return NotificationCompat.Builder(context, channelId(type))
            .setSmallIcon(SharedRes.images.rusthub_notification_icon.drawableResId)
            .setContentTitle(createTitle(type))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(createPendingIntent(type, deepLink))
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
            // Broadcast: `name` carries the remaining time, not a server name.
            NotificationType.ForceWipe -> context.getString(
                SharedRes.strings.force_wipe_notification_body.resourceId,
                name,
            )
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
            NotificationType.Wipe,
            NotificationType.ForceWipe -> ""
        }
        val summary = presenceSummary
            .toStatusSummaryOrNull(changedPlayersCount = playerNames.size)
            ?.let {
                context.getString(
                    SharedRes.strings.raid_presence_notification_status_summary.resourceId,
                    it.onlineCount,
                    it.offlineCount,
                    it.totalCount,
                )
            }
        return listOfNotNull(body.takeIf { it.isNotBlank() }, summary).joinToString("\n")
    }

    fun parseAndFormatWipeTime(wipeTimeString: String): String {
        val instant = Instant.parse(wipeTimeString)
        val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        return "%02d:%02d".format(localDateTime.hour, localDateTime.minute)
    }

    private fun createTitle(type: NotificationType): String = when (type) {
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_title.getString(context)
        NotificationType.RaidPresenceOnline ->
            SharedRes.strings.raid_presence_online_notification_title.getString(context)
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_offline_notification_title.getString(context)
        NotificationType.ForceWipe ->
            SharedRes.strings.force_wipe_notification_title.getString(context)
    }

    private fun channelDescription(type: NotificationType): String = when (type) {
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_channel_description.getString(context)
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_notification_channel_description.getString(context)
        NotificationType.ForceWipe ->
            SharedRes.strings.force_wipe_reminders_support.getString(context)
    }

    private fun channelName(type: NotificationType): String = when (type) {
        NotificationType.Wipe -> SharedRes.strings.wipe_notification_channel_name.getString(context)
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline ->
            SharedRes.strings.raid_presence_notification_channel_name.getString(context)
        NotificationType.ForceWipe ->
            SharedRes.strings.force_wipe_notification_channel_name.getString(context)
    }

    private fun channelId(type: NotificationType): String = when (type) {
        NotificationType.Wipe -> NotificationType.Wipe.name
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline -> RAID_PRESENCE_CHANNEL_ID
        NotificationType.ForceWipe -> NotificationType.ForceWipe.name
    }

    private fun rusthubNotificationManager(): NotificationManager =
        context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    /**
     * Builds the tap target.
     *
     * When [deepLink] is present the intent carries a `rusthub://open/...` URI
     * that the host resolves to a destination; otherwise it falls back to a
     * plain launch. The component stays explicit so the URI cannot be picked up
     * by another app.
     *
     * `FLAG_ACTIVITY_CLEAR_TASK` is deliberately absent — it used to tear down
     * whatever the user was doing. `CLEAR_TOP` reuses the existing task, but on
     * its own it never delivered the link through `onNewIntent`: for an
     * Activity in the standard launch mode it finishes the running instance and
     * starts a fresh one, so every tap threw away the back stack, and a launcher
     * tap afterwards stacked a second MainActivity on the task. `SINGLE_TOP`
     * (MainActivity is also `singleTop` in the manifest) keeps the running
     * instance: what is above it closes and the tap arrives in `onNewIntent`.
     */
    private fun createPendingIntent(
        type: NotificationType,
        deepLink: NotificationDeepLink?,
    ): PendingIntent {
        val packageName = context.packageName
        val intent = Intent().apply {
            component = ComponentName(
                packageName,
                "pl.cuyer.rusthub.android.MainActivity"
            )
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            deepLink?.let {
                action = Intent.ACTION_VIEW
                data = it.toUri()
            }
            putExtra(EXTRA_NOTIFICATION_TYPE, type.name)
        }
        return PendingIntent.getActivity(
            context,
            // Stable per target so re-notifying updates the pending intent
            // instead of leaking a new one each time (was Random.nextInt()).
            (type.name + deepLink?.path.orEmpty()).hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun NotificationDeepLink.toUri(): Uri =
        Uri.Builder()
            .scheme(NotificationDeepLink.SCHEME)
            .authority(NotificationDeepLink.HOST)
            .appendEncodedPath(path)
            .apply {
                if (this@toUri is NotificationDeepLink.Server && !name.isNullOrBlank()) {
                    appendQueryParameter(NotificationDeepLink.QUERY_NAME, name)
                }
            }
            .build()

    companion object {
        /** Read back by the host to attribute a `push_opened` event. */
        const val EXTRA_NOTIFICATION_TYPE = "rusthub.notification.type"
        const val DEFAULT_CHANNEL_ID = "notification_channel_name"
        private const val RAID_PRESENCE_CHANNEL_ID = "raid_presence_alerts"
        private const val PRESENCE_MONITORING_NOTIFICATION_ID = 8802

        /**
         * Channel ids that shipped under a `NotificationType` we have since
         * retired. Ids came from the enum constant name, so these are string
         * literals by necessity — the constants they mirrored are gone.
         */
        private val RETIRED_CHANNEL_IDS = listOf("MapWipe")
    }
}

private fun RaidPresenceSummary.toStatusSummaryOrNull(
    changedPlayersCount: Int,
): RaidPresenceSummary? {
    if (totalCount <= 0) return null
    if (onlineCount < 0 || offlineCount < 0) return null
    val hasMeaningfulBreakdown = onlineCount + offlineCount > 0
    if (!hasMeaningfulBreakdown) return null
    if (totalCount == changedPlayersCount && onlineCount == 0) return null
    if (totalCount == changedPlayersCount && offlineCount == 0) return null
    return this
}
