import Foundation
import FirebaseInstallations
import FirebaseMessaging
import UIKit
import UserNotifications
import shared

/// Wires the shared messaging seam (`IosMessagingBridge`) to
/// FirebaseInstallations / FirebaseMessaging, which only the host links.
enum MessagingBridge {
    static func register() {
        IosMessagingBridge.shared.fetchInstallationId = { callback in
            Installations.installations().installationID { id, error in
                callback(id, error?.localizedDescription)
            }
        }

        IosMessagingBridge.shared.subscribeTopic = { topic in
            Messaging.messaging().subscribe(toTopic: topic)
        }

        IosMessagingBridge.shared.unsubscribeTopic = { topic in
            Messaging.messaging().unsubscribe(fromTopic: topic)
        }
    }
}

/// APNs plumbing SwiftUI apps need an adaptor for: hand the device token to
/// FirebaseMessaging so topic sends can reach this install. Registration is
/// silent (no user prompt) — alert permission is asked separately by the
/// shared PermissionsController when a feature needs it.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // Must be in place before launch finishes: the tap that cold-starts the
        // app goes to whichever delegate is set by then, or to nobody.
        UNUserNotificationCenter.current().delegate = NotificationCenterDelegate.shared
        application.registerForRemoteNotifications()
        return true
    }

    func application(
        _ application: UIApplication,
        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data
    ) {
        Messaging.messaging().apnsToken = deviceToken
    }

    func application(
        _ application: UIApplication,
        didFailToRegisterForRemoteNotificationsWithError error: Error
    ) {
        debugLog("APNs registration failed: \(error.localizedDescription)")
    }
}

/// The two moments a RustHub push reaches app code.
///
/// Everything else happens without the app. The backend sends each push with
/// an APNs alert (thedome `ApnsAlerts`) whose localization keys resolve against
/// `Localizable.xcstrings`, so iOS draws it in the user's language while the app
/// is closed. Pushes used to be data-only, and iOS showed nothing at all.
final class NotificationCenterDelegate: NSObject, UNUserNotificationCenterDelegate {
    /// `UNUserNotificationCenter.delegate` is weak, so something has to own it.
    static let shared = NotificationCenterDelegate()

    /// iOS hides a notification that arrives while the app is in front unless
    /// the delegate asks for it; Android shows the same push either way. This
    /// also covers the local raid alarms, which the foreground silenced too.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler:
            @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    /// A tap. Routing and `push_opened` live in `IosNotificationTapHandler`,
    /// which reads the backend's data keys out of `userInfo`.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        if response.actionIdentifier == UNNotificationDefaultActionIdentifier {
            IosNotificationTapHandler.shared.handle(
                userInfo: response.notification.request.content.userInfo
            )
        }
        completionHandler()
    }
}
