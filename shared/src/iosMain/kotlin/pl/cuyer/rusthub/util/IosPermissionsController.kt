package pl.cuyer.rusthub.util

import dev.icerock.moko.permissions.DeniedAlwaysException
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionState
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import dev.icerock.moko.permissions.ios.PermissionsControllerProtocol
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * moko-permissions ships `PermissionsController` on iOS as a bare protocol with
 * no implementation in the published artifacts, so the app has to supply one.
 *
 * Without it `SettingsViewModel`, `ServerDetailsViewModel` and
 * `RaidFormViewModel` all fail to resolve from Koin and their screens crash the
 * moment they open — which they did, under SwiftUI as much as under Compose.
 *
 * RustHub only ever asks for `REMOTE_NOTIFICATION`, so that is the permission
 * this implements; anything else reports granted rather than blocking a caller
 * on a permission the app does not actually use.
 */
class IosPermissionsController : PermissionsControllerProtocol {

    override suspend fun providePermission(permission: Permission) {
        if (permission != Permission.REMOTE_NOTIFICATION) return

        when (getPermissionState(permission)) {
            PermissionState.Granted -> return
            // iOS only shows the system prompt once; afterwards the only route
            // is Settings, which is what DeniedAlways signals to the caller.
            PermissionState.DeniedAlways -> throw DeniedAlwaysException(permission)
            else -> Unit
        }

        val granted = suspendCancellableCoroutine { continuation ->
            UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
                options = UNAuthorizationOptionAlert or
                    UNAuthorizationOptionSound or
                    UNAuthorizationOptionBadge,
            ) { granted, _ ->
                if (continuation.isActive) continuation.resume(granted)
            }
        }

        // Deliberately not registering for APNs here: iOS push is not
        // implemented yet (MessagingTokenManager.ios still returns null), and
        // Firebase Messaging owns that registration when it is.
        if (!granted) throw DeniedAlwaysException(permission)
    }

    override suspend fun isPermissionGranted(permission: Permission): Boolean =
        getPermissionState(permission) == PermissionState.Granted

    override suspend fun getPermissionState(permission: Permission): PermissionState {
        if (permission != Permission.REMOTE_NOTIFICATION) return PermissionState.Granted

        return suspendCancellableCoroutine { continuation ->
            UNUserNotificationCenter.currentNotificationCenter()
                .getNotificationSettingsWithCompletionHandler { settings ->
                    if (!continuation.isActive) return@getNotificationSettingsWithCompletionHandler
                    val state = when (settings?.authorizationStatus) {
                        UNAuthorizationStatusAuthorized,
                        UNAuthorizationStatusProvisional,
                        -> PermissionState.Granted

                        UNAuthorizationStatusDenied -> PermissionState.DeniedAlways
                        UNAuthorizationStatusNotDetermined -> PermissionState.NotDetermined
                        else -> PermissionState.NotDetermined
                    }
                    continuation.resume(state)
                }
        }
    }

    override fun openAppSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any?>()) { }
        }
    }
}
