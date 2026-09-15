import Foundation
import FirebaseAnalytics
import StoreKit

/// Swift side of the shared `Analytics` bridge.
///
/// `:shared` declares no CocoaPods dependencies, so Kotlin cannot reach the
/// Firebase SDK directly. The shared module hands event names and parameters
/// across as plain values and this type forwards them, mirroring
/// `CrashReporterBridge`.
@objc public class AnalyticsBridge: NSObject {

    /// Decides, on every launch, whether this install may send Analytics. Call it right
    /// after `FirebaseApp.configure()`, before anything logs.
    ///
    /// Debug builds share the release bundle id, so whatever they send lands in the
    /// production iOS stream: they stay silent unless `rusthub_analytics_debug` is set.
    /// Release builds collect, except under the `rusthub_skip_consent` automation flag
    /// the store screenshot driver raises, which also outranks the opt-in. The keys are
    /// the shared `AutomationFlags` (iosMain) ones, read directly as `AdsBridge` does.
    ///
    /// The value is written even when neither key is set, because the SDK persists it
    /// and ranks it above the `Info.plist` default from then on: a simulator that once
    /// ran the screenshot driver, or once opted in, would otherwise keep that setting.
    ///
    /// To verify events from a Debug build on the simulator, opt in and launch in debug
    /// mode, whose events GA4's Developer traffic filter keeps out of reports:
    ///
    ///     xcrun simctl spawn <udid> defaults write pl.cuyer.rusthub.ios \
    ///         rusthub_analytics_debug -bool YES
    ///     xcrun simctl launch <udid> pl.cuyer.rusthub.ios -FIRDebugEnabled
    static func applyCollectionPolicy() {
        let defaults = UserDefaults.standard
        let enabled: Bool
        if defaults.bool(forKey: "rusthub_skip_consent") {
            enabled = false
        } else {
            #if DEBUG
            enabled = defaults.bool(forKey: "rusthub_analytics_debug")
            #else
            enabled = true
            #endif
        }
        Analytics.setAnalyticsCollectionEnabled(enabled)
        debugLog("AnalyticsBridge: collection enabled=\(enabled)")
    }

    /// Firebase's own limit for string parameter values.
    private static let maxParameterLength = 100

    /// Firebase accepts `String`, `Int`, `Double` and `Bool` (as `NSNumber`)
    /// parameter values. Kotlin `Boolean` arrives as `NSNumber` already, so the
    /// map only needs unsupported types coerced to `String`.
    @objc(logEvent:parameters:)
    public static func logEvent(_ name: String, parameters: [String: Any]) {
        guard !name.isEmpty else { return }
        var sanitized: [String: Any] = [:]
        for (key, value) in parameters {
            switch value {
            case let value as String:
                // Match the Android actual, which caps at 100 chars. Firebase
                // truncates anyway, but doing it here keeps the two platforms
                // reporting identical values.
                sanitized[key] = String(value.prefix(maxParameterLength))
            case let value as NSNumber:
                sanitized[key] = value
            default:
                sanitized[key] = String(describing: value)
            }
        }
        Analytics.logEvent(name, parameters: sanitized.isEmpty ? nil : sanitized)
    }
}

/// Hands App Store purchases to Google Analytics as `in_app_purchase`.
///
/// Firebase collects that event by itself only for StoreKit 1 transactions,
/// and RevenueCat buys through StoreKit 2 (purchases-kmp maps its default
/// StoreKit version to 2), so no iOS purchase ever reached Analytics. Once the
/// shared billing repository's purchase call succeeds it passes the App Store
/// product id through `IosPurchaseAnalyticsBridge` (configured in
/// `iOSApp.init`); this reads StoreKit's latest transaction for that product
/// and logs it with `Analytics.logTransaction(_:)`, which builds the event,
/// revenue included. Verified transactions only, each at most once per install.
enum PurchaseAnalyticsBridge {

    private static let loggedTransactionIdsKey = "analytics.loggedTransactionIds"

    /// Enough to recognise a transaction handed over again; older ids drop off.
    private static let loggedTransactionIdsLimit = 20

    static func log(productId: String) {
        Task { @MainActor in
            await logLatestTransaction(for: productId)
        }
    }

    @MainActor
    private static func logLatestTransaction(for productId: String) async {
        guard let result = await StoreKit.Transaction.latest(for: productId),
              case .verified(let transaction) = result
        else { return }
        guard markFirstLog(of: transaction) else { return }
        Analytics.logTransaction(transaction)
    }

    /// False for a transaction already logged, so a purchase StoreKit answers
    /// with an earlier transaction (buying what the account already owns) is
    /// not counted a second time.
    @MainActor
    private static func markFirstLog(of transaction: StoreKit.Transaction) -> Bool {
        let id = String(transaction.id)
        let defaults = UserDefaults.standard
        var logged = defaults.stringArray(forKey: loggedTransactionIdsKey) ?? []
        guard !logged.contains(id) else { return false }
        logged.append(id)
        defaults.set(
            Array(logged.suffix(loggedTransactionIdsLimit)),
            forKey: loggedTransactionIdsKey
        )
        return true
    }
}
