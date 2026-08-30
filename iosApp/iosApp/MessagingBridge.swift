import Foundation
import FirebaseInstallations
import FirebaseMessaging
import UIKit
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
        NSLog("APNs registration failed: \(error.localizedDescription)")
    }
}
