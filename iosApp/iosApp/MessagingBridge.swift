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
            Task { @MainActor in TopicOperations.request(topic, subscribe: true) }
        }

        IosMessagingBridge.shared.unsubscribeTopic = { topic in
            Task { @MainActor in TopicOperations.request(topic, subscribe: false) }
        }
    }
}

/// Topic changes held until FirebaseMessaging can act on them.
///
/// FirebaseMessaging refuses a topic operation made before the APNs token is set: it has to
/// register the install first, answers "No APNS token specified" and keeps nothing. The startup
/// re-sync (`SyncForceWipeTopicsUseCase`) usually runs before
/// `didRegisterForRemoteNotificationsWithDeviceToken` has delivered one, and no completion was
/// passed, so that sync failed without a trace. Requests wait here until the token arrives; the
/// last request per topic wins.
@MainActor
enum TopicOperations {
    private static var pending: [String: Bool] = [:]

    static func request(_ topic: String, subscribe: Bool) {
        guard Messaging.messaging().apnsToken != nil else {
            pending[topic] = subscribe
            debugLog("Topic \(topic) (subscribe=\(subscribe)) waits for the APNs token")
            return
        }
        perform(topic, subscribe: subscribe)
    }

    /// Called once `Messaging.messaging().apnsToken` is set.
    static func apnsTokenArrived() {
        let queued = pending
        pending.removeAll()
        debugLog("APNs token set, replaying \(queued.count) topic request(s)")
        for (topic, subscribe) in queued {
            perform(topic, subscribe: subscribe)
        }
    }

    private static func perform(_ topic: String, subscribe: Bool) {
        let completion: (Error?) -> Void = { error in
            if let error {
                let operation = subscribe ? "subscribe to" : "unsubscribe from"
                debugLog("Topic \(operation) \(topic) failed: \(error.localizedDescription)")
            }
        }
        if subscribe {
            Messaging.messaging().subscribe(toTopic: topic, completion: completion)
        } else {
            Messaging.messaging().unsubscribe(fromTopic: topic, completion: completion)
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
        Task { @MainActor in TopicOperations.apnsTokenArrived() }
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
