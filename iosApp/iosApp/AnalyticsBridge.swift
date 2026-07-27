import Foundation
import FirebaseAnalytics

/// Swift side of the shared `Analytics` bridge.
///
/// `:shared` declares no CocoaPods dependencies, so Kotlin cannot reach the
/// Firebase SDK directly. The shared module hands event names and parameters
/// across as plain values and this type forwards them, mirroring
/// `CrashReporterBridge`.
@objc public class AnalyticsBridge: NSObject {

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
