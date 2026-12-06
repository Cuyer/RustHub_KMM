package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console_wipe_notification_body
import pl.cuyer.rusthub.console_wipe_notification_title
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import pl.cuyer.rusthub.domain.model.forceWipeReminderHours
import pl.cuyer.rusthub.force_wipe_notification_body
import pl.cuyer.rusthub.force_wipe_notification_in_hours
import pl.cuyer.rusthub.force_wipe_notification_title
import pl.cuyer.rusthub.raid_presence_offline_notification_title
import pl.cuyer.rusthub.raid_presence_online_notification_title
import pl.cuyer.rusthub.wipe_notification_body
import pl.cuyer.rusthub.wipe_notification_title

expect class NotificationPresenter {
    fun show(
        name: String,
        type: NotificationType,
        timestamp: String,
        deepLink: NotificationDeepLink? = null,
        minutes: Int? = null,
    )

    fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
        deepLink: NotificationDeepLink? = null,
    )
}

internal fun notificationTitle(type: NotificationType, strings: StringProvider): String = when (type) {
    NotificationType.Wipe -> strings.get(SharedRes.strings.wipe_notification_title)
    NotificationType.RaidPresenceOnline -> strings.get(SharedRes.strings.raid_presence_online_notification_title)
    NotificationType.RaidPresenceOffline -> strings.get(SharedRes.strings.raid_presence_offline_notification_title)
    NotificationType.ForceWipe -> strings.get(SharedRes.strings.force_wipe_notification_title)
    NotificationType.ConsoleWipe -> strings.get(SharedRes.strings.console_wipe_notification_title)
}

/**
 * The body for a single-server or broadcast alert; raid presence builds its own.
 * [clockTime] formats [timestamp] as local HH:mm and is only called for a PC wipe.
 */
internal fun notificationBody(
    type: NotificationType,
    name: String,
    timestamp: String,
    minutes: Int?,
    strings: StringProvider,
    clockTime: (String) -> String,
): String = when (type) {
    NotificationType.Wipe -> strings.get(SharedRes.strings.wipe_notification_body, name, clockTime(timestamp))
    NotificationType.ConsoleWipe -> strings.get(SharedRes.strings.console_wipe_notification_body, name)
    // Broadcast. v2 carries `minutes`, so the whole sentence is one localized plural;
    // anything else keeps the old body with the backend's language-neutral "24h"/"1h".
    NotificationType.ForceWipe -> forceWipeReminderHours(minutes)
        ?.let { hours -> strings.getPlural(SharedRes.plurals.force_wipe_notification_in_hours, hours, hours) }
        ?: strings.get(SharedRes.strings.force_wipe_notification_body, name)
    NotificationType.RaidPresenceOnline,
    NotificationType.RaidPresenceOffline -> ""
}
