package pl.cuyer.rusthub.util

import dev.icerock.moko.permissions.DeniedAlwaysException
import dev.icerock.moko.permissions.DeniedException
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionState
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.RequestCanceledException
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION

/**
 * Flattened outcome of asking for notification access, so callers branch on a
 * value instead of on which exception moko happened to throw.
 */
enum class NotificationPermissionResult {
    GRANTED,

    /** Refused for now — the OS can still show the prompt again later. */
    DENIED,

    /** Only recoverable through system settings. */
    DENIED_ALWAYS,
}

/**
 * Resolves notification access, prompting only when the OS can actually show a
 * prompt.
 *
 * Checking the state first is not an optimisation. Below API 33 there is no
 * runtime permission behind notifications: moko's delegate reports the state
 * from `areNotificationsEnabled()` and `getPlatformPermission()` returns an
 * empty list. Requesting that empty list gives `RequestMultiplePermissions`
 * nothing to ask for, so it answers synchronously with an empty result, which
 * moko reads back as a cancelled request. A bare `providePermission` therefore
 * fails on Android 11 and 12 even while notifications are switched on — and
 * `minSdk` is 30, so those devices are in scope.
 */
suspend fun PermissionsController.resolveNotificationPermission(): NotificationPermissionResult {
    return when (getPermissionState(Permission.REMOTE_NOTIFICATION)) {
        PermissionState.Granted -> NotificationPermissionResult.GRANTED
        PermissionState.DeniedAlways -> NotificationPermissionResult.DENIED_ALWAYS
        else -> try {
            providePermission(Permission.REMOTE_NOTIFICATION)
            NotificationPermissionResult.GRANTED
        } catch (_: DeniedAlwaysException) {
            NotificationPermissionResult.DENIED_ALWAYS
        } catch (_: DeniedException) {
            NotificationPermissionResult.DENIED
        } catch (_: RequestCanceledException) {
            NotificationPermissionResult.DENIED
        }
    }
}
