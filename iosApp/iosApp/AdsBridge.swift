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

    static func register() {
        IosAdsBridge.shared.gatherConsent = { callback in
          DispatchQueue.main.async {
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
                    if canRequest, !IosAdsBridge.shared.isSdkStarted {
                        MobileAds.shared.start { _ in
                            IosAdsBridge.shared.isSdkStarted = true
                            callback(KotlinBoolean(bool: true), KotlinBoolean(bool: privacyRequired), formError?.localizedDescription)
                        }
                        return
                    }
                    callback(KotlinBoolean(bool: canRequest), KotlinBoolean(bool: privacyRequired), formError?.localizedDescription)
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
