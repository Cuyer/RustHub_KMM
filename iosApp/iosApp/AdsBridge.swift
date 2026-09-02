import AppTrackingTransparency
import Foundation
import GoogleMobileAds
import UserMessagingPlatform
import UIKit
import shared

/// Wires the shared Compose banner slot (`IosAdsBridge`) to the classic
/// Google Mobile Ads SDK, which only the host app links. Swift stays a thin
/// factory: the eligibility gate and placement logic live in `:shared`.
enum AdsBridge {
    private static func rootViewController() -> UIViewController? {
        UIApplication.shared.connectedScenes
            .compactMap { ($0 as? UIWindowScene)?.keyWindow }
            .first?.rootViewController
    }

    /// Shows the system App Tracking Transparency prompt when it has never been
    /// answered. iOS only presents it while the app is active and only when
    /// Info.plist carries `NSUserTrackingUsageDescription` (InfoPlist.xcstrings
    /// localizes it); otherwise the request resolves at once, so this never
    /// stalls the ads pipeline. Google Mobile Ads reads the resulting status
    /// itself, which is why it runs before `MobileAds.start`.
    private static func requestTrackingAuthorizationIfNeeded(then completion: @escaping () -> Void) {
        guard ATTrackingManager.trackingAuthorizationStatus == .notDetermined else {
            completion()
            return
        }
        let request = {
            ATTrackingManager.requestTrackingAuthorization { status in
                NSLog("AdsBridge: tracking authorization status=\(status.rawValue)")
                DispatchQueue.main.async(execute: completion)
            }
        }
        if UIApplication.shared.applicationState == .active {
            request()
            return
        }
        // Asked during launch, before the scene is active: the system would
        // silently answer notDetermined, so wait for activation first.
        var token: NSObjectProtocol?
        token = NotificationCenter.default.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil,
            queue: .main
        ) { _ in
            if let token { NotificationCenter.default.removeObserver(token) }
            request()
        }
    }

    /// The shared `AutomationFlags` (iosMain) read the same defaults: a
    /// screenshot or UI-automation run that has not asked for ads by name
    /// gets no UMP form, no tracking prompt and no ad SDK start, the way
    /// Android's `MainActivity.requestAdsConsent` returns early under its flag.
    private static var adsSuppressedForAutomation: Bool {
        let defaults = UserDefaults.standard
        return defaults.bool(forKey: "rusthub_skip_consent") && !defaults.bool(forKey: "rusthub_automation_ads")
    }

    static func register() {
        IosAdsBridge.shared.gatherConsent = { callback in
          DispatchQueue.main.async {
            if adsSuppressedForAutomation {
                NSLog("AdsBridge: automation flag set, skipping consent, tracking prompt and SDK start")
                callback(KotlinBoolean(bool: false), KotlinBoolean(bool: false), nil)
                return
            }
            NSLog("AdsBridge: consent info update starting")
            let parameters = RequestParameters()
            #if targetEnvironment(simulator)
            // Simulator-only: pretend to be outside every regulated region so
            // automated runs get past the GDPR form (no tap injection on this
            // host). Real devices — debug or release — keep the real flow.
            let debugSettings = DebugSettings()
            debugSettings.geography = .other
            parameters.debugSettings = debugSettings
            #endif
            ConsentInformation.shared.requestConsentInfoUpdate(with: parameters) { updateError in
                if let updateError {
                    callback(KotlinBoolean(bool: false), KotlinBoolean(bool: false), updateError.localizedDescription)
                    return
                }
                let finish: (Error?) -> Void = { formError in
                    let canRequest = ConsentInformation.shared.canRequestAds
                    NSLog("AdsBridge: finish canRequestAds=\(canRequest)")
                    let privacyRequired =
                        ConsentInformation.shared.privacyOptionsRequirementStatus == .required
                    let startAndReport = {
                        if canRequest, !IosAdsBridge.shared.isSdkStarted {
                            MobileAds.shared.start { _ in
                                IosAdsBridge.shared.isSdkStarted = true
                                callback(KotlinBoolean(bool: true), KotlinBoolean(bool: privacyRequired), formError?.localizedDescription)
                            }
                            return
                        }
                        callback(KotlinBoolean(bool: canRequest), KotlinBoolean(bool: privacyRequired), formError?.localizedDescription)
                    }
                    // App Tracking Transparency comes after the UMP form and before
                    // the SDK starts, the order Google documents, and only when ads
                    // may load at all: a user who refused consent gets no ads, so
                    // there is nothing to ask tracking permission for.
                    if canRequest {
                        requestTrackingAuthorizationIfNeeded(then: startAndReport)
                    } else {
                        startAndReport()
                    }
                }
                NSLog("AdsBridge: consent info updated, error=none; presenting form if required")
                if let root = rootViewController() {
                    ConsentForm.loadAndPresentIfRequired(from: root) { formError in
                        finish(formError)
                    }
                } else {
                    finish(nil)
                }
            }
          }
        }

        IosAdsBridge.shared.consentStatus = {
            KotlinBoolean(bool: ConsentInformation.shared.canRequestAds)
        }

        IosAdsBridge.shared.showPrivacyOptions = { onDismiss in
            guard let root = rootViewController() else {
                onDismiss(nil)
                return
            }
            ConsentForm.presentPrivacyOptionsForm(from: root) { error in
                onDismiss(error?.localizedDescription)
            }
        }

        IosAdsBridge.shared.bannerHeight = { widthPt in
            let h = currentOrientationAnchoredAdaptiveBanner(
                width: CGFloat(truncating: widthPt)
            ).size.height
            return KotlinDouble(double: Double(h))
        }

        IosAdsBridge.shared.loadRewarded = { adUnitId, onResult in
            RewardedAd.load(with: adUnitId, request: Request()) { ad, error in
                RewardedHolder.shared.ad = ad
                onResult(KotlinBoolean(bool: ad != nil), error?.localizedDescription)
            }
        }

        IosAdsBridge.shared.showRewarded = { onRewarded, onDismissed, onFailed in
            DispatchQueue.main.async {
                guard let ad = RewardedHolder.shared.ad, let root = rootViewController() else {
                    onFailed("No rewarded ad loaded")
                    return
                }
                RewardedHolder.shared.onDismissed = { onDismissed() }
                ad.fullScreenContentDelegate = RewardedHolder.shared
                ad.present(from: root) {
                    onRewarded()
                }
            }
        }

        IosAdsBridge.shared.bannerViewFactory = { adUnitId, widthPt in
            let size = currentOrientationAnchoredAdaptiveBanner(
                width: CGFloat(truncating: widthPt)
            )
            let banner = BannerView(adSize: size)
            banner.adUnitID = adUnitId
            banner.rootViewController = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.keyWindow }
                .first?.rootViewController
            banner.load(Request())
            return banner
        }
    }
}

/// Retains the loaded rewarded ad and its delegate between load and present —
/// GMA holds both weakly.
final class RewardedHolder: NSObject, FullScreenContentDelegate {
    static let shared = RewardedHolder()
    var ad: RewardedAd?
    var onDismissed: (() -> Void)?

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        self.ad = nil
        onDismissed?()
        onDismissed = nil
    }

    func ad(
        _ ad: FullScreenPresentingAd,
        didFailToPresentFullScreenContentWithError error: Error
    ) {
        self.ad = nil
        onDismissed?()
        onDismissed = nil
    }
}
