package pl.cuyer.rusthub.util

import kotlinx.datetime.LocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.raid_notification_body
import pl.cuyer.rusthub.raid_notification_title
import pl.cuyer.rusthub.domain.model.Raid
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

actual class AlarmScheduler {
    private val stringProvider = StringProvider()

    actual fun canScheduleExactAlarms(): Boolean = true

    actual fun requestExactAlarmPermission() {
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(
                options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
                completionHandler = { _, _ -> },
            )
    }

    actual fun schedule(raid: Raid) {
        val content = UNMutableNotificationContent().apply {
            setTitle(stringProvider.get(SharedRes.strings.raid_notification_title))
            setBody(stringProvider.get(SharedRes.strings.raid_notification_body, raid.name))
            setSound(UNNotificationSound.defaultSound())
        }
        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
            dateComponents = raid.dateTime.toDateComponents(),
            repeats = false,
        )
        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = raid.notificationId,
            content = content,
            trigger = trigger,
        )
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.requestAuthorizationWithOptions(
            options = UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
            completionHandler = { granted, _ ->
                if (granted) {
                    center.addNotificationRequest(request, withCompletionHandler = null)
                }
            },
        )
    }

    actual fun cancel(raid: Raid) {
        UNUserNotificationCenter.currentNotificationCenter()
            .removePendingNotificationRequestsWithIdentifiers(listOf(raid.notificationId))
    }
}

private val Raid.notificationId: String
    get() = "raid-alarm-$id"

private fun LocalDateTime.toDateComponents(): NSDateComponents =
    NSDateComponents().apply {
        year = this@toDateComponents.year.toLong()
        month = this@toDateComponents.monthNumber.toLong()
        day = this@toDateComponents.dayOfMonth.toLong()
        hour = this@toDateComponents.hour.toLong()
        minute = this@toDateComponents.minute.toLong()
        second = this@toDateComponents.second.toLong()
    }
