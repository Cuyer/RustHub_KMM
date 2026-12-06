package pl.cuyer.rusthub.util

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.raid_presence_notification_status_summary
import pl.cuyer.rusthub.raid_presence_offline_notification_body_multiple
import pl.cuyer.rusthub.raid_presence_offline_notification_body_single
import pl.cuyer.rusthub.raid_presence_online_notification_body_multiple
import pl.cuyer.rusthub.raid_presence_online_notification_body_single
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
actual class NotificationPresenter {
    private val stringProvider = StringProvider()

    actual fun show(
        name: String,
        type: NotificationType,
        timestamp: String,
        deepLink: NotificationDeepLink?,
        minutes: Int?,
    ) {
        showNotification(
            identifier = (type.name + name + timestamp).hashCode().toString(),
            title = notificationTitle(type, stringProvider),
            body = notificationBody(type, name, timestamp, minutes, stringProvider, ::parseAndFormatWipeTime),
            deepLink = deepLink,
        )
    }

    actual fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
        deepLink: NotificationDeepLink?,
    ) {
        showNotification(
            identifier = (type.name + raidName + playerNames.joinToString()).hashCode().toString(),
            title = notificationTitle(type, stringProvider),
            body = createPresenceBody(raidName, playerNames, type, presenceSummary),
            deepLink = deepLink,
        )
    }

    private fun showNotification(
        identifier: String,
        title: String,
        body: String,
        deepLink: NotificationDeepLink?,
    ) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        val content = UNMutableNotificationContent().apply {
            setTitle(title)
            setBody(body)
            setSound(UNNotificationSound.defaultSound())
            // Not how iOS routes a push tap. Nothing on iOS calls this
            // presenter: the system draws remote pushes from the APNs alert the
            // backend sends, and IosNotificationTapHandler routes their taps
            // from the FCM data keys. It does not read this key, so a
            // notification posted through here would open without routing.
            deepLink?.let { setUserInfo(mapOf(USER_INFO_DEEP_LINK to it.path)) }
        }
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = identifier,
            content = content,
            trigger = null,
        )
        center.requestAuthorizationWithOptions(
            options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
            completionHandler = { granted, _ ->
                if (granted) {
                    center.addNotificationRequest(request, withCompletionHandler = null)
                }
            },
        )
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
                    stringProvider.get(
                        SharedRes.strings.raid_presence_online_notification_body_single,
                        playerNames.first(),
                        raidName,
                    )
                } else {
                    stringProvider.get(
                        SharedRes.strings.raid_presence_online_notification_body_multiple,
                        playerNames.size,
                        raidName,
                    )
                }
            }

            NotificationType.RaidPresenceOffline -> {
                if (playerNames.size == 1) {
                    stringProvider.get(
                        SharedRes.strings.raid_presence_offline_notification_body_single,
                        playerNames.first(),
                        raidName,
                    )
                } else {
                    stringProvider.get(
                        SharedRes.strings.raid_presence_offline_notification_body_multiple,
                        playerNames.size,
                        raidName,
                    )
                }
            }

            NotificationType.Wipe,
            NotificationType.ForceWipe,
            NotificationType.ConsoleWipe -> ""
        }
        val summary = presenceSummary
            .toStatusSummaryOrNull(changedPlayersCount = playerNames.size)
            ?.let {
                stringProvider.get(
                    SharedRes.strings.raid_presence_notification_status_summary,
                    it.onlineCount,
                    it.offlineCount,
                    it.totalCount,
                )
            }
        return listOfNotNull(body.takeIf { it.isNotBlank() }, summary).joinToString("\n")
    }

    private fun parseAndFormatWipeTime(wipeTimeString: String): String {
        val instant = Instant.parse(wipeTimeString)
        val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        return "${localDateTime.hour.twoDigits()}:${localDateTime.minute.twoDigits()}"
    }

    private companion object {
        const val USER_INFO_DEEP_LINK = "rusthub.deepLink"
    }
}

private fun Int.twoDigits(): String = toString().padStart(2, '0')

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
