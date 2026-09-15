import Foundation
import FirebaseRemoteConfig
import shared

/// Swift side of the shared `RemoteConfig` actual.
///
/// `:shared` declares no CocoaPods dependencies, so Kotlin cannot reach
/// FirebaseRemoteConfig directly. Kotlin owns the keys, the in-app defaults and
/// the iOS-only pins; this type only hands Firebase's values across, mirroring
/// `AnalyticsBridge`.
///
/// Both modules export a type named `RemoteConfig`, so each one is spelled with
/// its module name here.
enum RemoteConfigBridge {

    /// Release matches Android's hourly minimum. Debug builds use a minute, so a
    /// console change shows up on a launch a minute later.
    #if DEBUG
    private static let minimumFetchInterval: TimeInterval = 60
    #else
    private static let minimumFetchInterval: TimeInterval = 3600
    #endif

    /// Created on first use in `register()`, after `FirebaseApp.configure()`.
    private static let config = FirebaseRemoteConfig.RemoteConfig.remoteConfig()

    private static let lock = NSLock()

    /// Callers waiting on the fetch in flight; empty when there is none.
    private static var waiting: [(Bool, String?) -> Void] = []

    static func register() {
        let settings = RemoteConfigSettings()
        settings.minimumFetchInterval = minimumFetchInterval
        config.configSettings = settings

        shared.RemoteConfig.companion.configure(
            setDefaults: { defaults in
                config.setDefaults(defaults.mapValues { $0 as NSString })
            },
            fetchAndActivate: { completion in
                startOrJoinFetch { activated, error in
                    completion(KotlinBoolean(bool: activated), error)
                }
            },
            getBoolean: { key in
                KotlinBoolean(bool: config.configValue(forKey: key).boolValue)
            },
            getLong: { key in
                KotlinLong(longLong: config.configValue(forKey: key).numberValue.int64Value)
            },
            getString: { key in
                config.configValue(forKey: key).stringValue
            }
        )
    }

    /// Firebase answers a fetch requested while another is in flight at once:
    /// with the previous status, or a failure if no fetch has finished yet. The
    /// startup fetch and a screen's own `fetchAndActivate()` overlap on a cold
    /// start, so later callers join the fetch in flight instead and read what it
    /// activated, as they would on Android.
    private static func startOrJoinFetch(completion: @escaping (Bool, String?) -> Void) {
        lock.lock()
        waiting.append(completion)
        let isFetchInFlight = waiting.count > 1
        lock.unlock()
        guard !isFetchInFlight else { return }

        // Fetch, then activate, rather than `fetchAndActivate`: its status says
        // "fetched from remote" even when nothing changed, while `activate`
        // reports `changed`, which is what the Android Boolean means.
        config.fetch { status, error in
            guard status == .success else {
                finish(
                    activated: false,
                    error: error?.localizedDescription ?? "fetch status \(status.rawValue)"
                )
                return
            }
            config.activate { changed, error in
                finish(activated: changed, error: error?.localizedDescription)
            }
        }
    }

    private static func finish(activated: Bool, error: String?) {
        lock.lock()
        let completions = waiting
        waiting.removeAll()
        lock.unlock()
        for completion in completions {
            completion(activated, error)
        }
    }
}
