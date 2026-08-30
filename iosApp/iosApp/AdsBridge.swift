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
            let parameters = RequestParameters()
            ConsentInformation.shared.requestConsentInfoUpdate(with: parameters) { updateError in
                if let updateError {
                    callback(KotlinBoolean(bool: false), KotlinBoolean(bool: false), updateError.localizedDescription)
                    return
                }
                let finish: (Error?) -> Void = { formError in
                    let canRequest = ConsentInformation.shared.canRequestAds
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
                if let root = rootViewController() {
                    ConsentForm.loadAndPresentIfRequired(from: root) { formError in
                        finish(formError)
                    }
                } else {
                    finish(nil)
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
