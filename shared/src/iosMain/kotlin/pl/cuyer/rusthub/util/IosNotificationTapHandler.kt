package pl.cuyer.rusthub.util

import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.consoleServerDeepLink

/**
 * What a tap on a RustHub push does on iOS: route it, then log `push_opened`.
 *
 * `NotificationCenterDelegate` in `MessagingBridge.swift` hands over the tapped
 * notification's `userInfo`. FCM puts the backend's data keys there, next to the
 * `aps` alert the system drew, so this reads the same `type`, `serverId`,
 * `consoleServerId` and `raidId` that `RustHubFirebaseMessagingService` reads on Android.
 *
 * Android splits the work in two: `NotificationPresenter.android` turns those
 * keys into a `rusthub://open/...` URI while it posts the notification, and
 * `NotificationIntentHandler` routes the URI and logs the open on the tap.
 * iOS never posts these notifications itself, so both halves happen here, and
 * the URI is built the same way and handed to [IosDeepLinkBridge] like any link
 * from `onOpenURL`.
 *
 * `push_received` is deliberately not logged on iOS. A push that arrives in the
 * background runs no app code (that would take a Notification Service
 * Extension), and counting only foreground arrivals would pair most opens with
 * no receipt, which pushes the per-type open rate the two events exist for past
 * 100%.
 */
object IosNotificationTapHandler {

    private val analytics = AppAnalytics()

    fun handle(userInfo: Map<Any?, *>) {
        // Without one of our types the push is not the backend's: a Firebase
        // console test, or a local raid alarm. Android only attributes opens of
        // notifications its presenter posted, so neither is counted there either.
        val type = (userInfo[KEY_TYPE] as? String)?.toNotificationType() ?: return
        val url = userInfo.deepLinkFor(type)?.toUrlString()
        url?.let { IosDeepLinkBridge.handle(it) }
        analytics.log(AnalyticsEvent.PushOpened(type = type.name, hadDeepLink = url != null))
    }

    private fun Map<Any?, *>.deepLinkFor(type: NotificationType): NotificationDeepLink? =
        when (type) {
            // Both ids are optional, as on Android: an older payload without one
            // still opens the app, just without a destination.
            NotificationType.Wipe -> (this[KEY_SERVER_ID] as? String)?.toLongOrNull()?.let {
                NotificationDeepLink.Server(id = it, name = this[KEY_NAME] as? String)
            }

            NotificationType.ForceWipe -> NotificationDeepLink.Servers

            NotificationType.ConsoleWipe ->
                consoleServerDeepLink(this[KEY_CONSOLE_SERVER_ID] as? String, this[KEY_NAME] as? String)

            NotificationType.RaidPresenceOnline,
            NotificationType.RaidPresenceOffline ->
                (this[KEY_RAID_ID] as? String)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { NotificationDeepLink.Raid(it) }
        }

    /**
     * The URI `NotificationPresenter.android` builds with `Uri.Builder`. Set
     * through `path`, not `percentEncodedPath`: the latter raises an Objective-C
     * exception for a character it rejects, which Kotlin cannot catch.
     */
    private fun NotificationDeepLink.toUrlString(): String? {
        val components = NSURLComponents()
        components.scheme = NotificationDeepLink.SCHEME
        components.host = NotificationDeepLink.HOST
        components.path = "/$path"
        val linkName = when (this) {
            is NotificationDeepLink.Server -> name
            is NotificationDeepLink.ConsoleServer -> name
            else -> null
        }
        if (!linkName.isNullOrBlank()) {
            components.queryItems = listOf(
                NSURLQueryItem(name = NotificationDeepLink.QUERY_NAME, value = linkName),
            )
        }
        return components.string
    }

    /** As lenient as the Android service; the backend sends the enum name. */
    private fun String.toNotificationType(): NotificationType? =
        NotificationType.entries.firstOrNull { it.name.normalized() == normalized() }

    private fun String.normalized(): String = filter { it.isLetterOrDigit() }.lowercase()

    // thedome's FcmPayloadKeys, which the Android service reads as literals too.
    private const val KEY_TYPE = "type"
    private const val KEY_NAME = "name"
    private const val KEY_SERVER_ID = "serverId"
    private const val KEY_RAID_ID = "raidId"
    private const val KEY_CONSOLE_SERVER_ID = "consoleServerId"
}
