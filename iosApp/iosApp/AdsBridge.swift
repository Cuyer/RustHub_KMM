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
        #if targetEnvironment(simulator)
        // Simulator-only, and for the same reason as the UMP geography bypass
        // below: this host has no tap injection, so a modal ATT prompt stalls
        // the whole ads pipeline forever — `MobileAds.start` never runs, the
        // slot never becomes eligible, and the banner can never be inspected.
        // Real devices, debug or release, keep the real prompt.
        completion()
        return
        #endif
        guard ATTrackingManager.trackingAuthorizationStatus == .notDetermined else {
            completion()
            return
        }
        let request = {
            ATTrackingManager.requestTrackingAuthorization { status in
                debugLog("AdsBridge: tracking authorization status=\(status.rawValue)")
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
                debugLog("AdsBridge: automation flag set, skipping consent, tracking prompt and SDK start")
                callback(KotlinBoolean(bool: false), KotlinBoolean(bool: false), nil)
                return
            }
            debugLog("AdsBridge: consent info update starting")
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
                    debugLog("AdsBridge: finish canRequestAds=\(canRequest)")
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
                debugLog("AdsBridge: consent info updated, error=none; presenting form if required")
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

        // The STANDARD anchored adaptive size, matching Android's
        // `AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize`. The large
        // variant is documented for non-scrolling layouts and can take a fifth
        // of the screen; every RustHub screen scrolls, and on a phone the large
        // slot plus its control row was a third of every portrait screen. The
        // orientation is read from the screen rather than through the
        // deprecated current-orientation helper. Google documents these calls
        // as main-queue only; every caller here is on the Compose main thread.
        IosAdsBridge.shared.bannerHeight = { widthPt in
            let h = anchoredAdaptiveBanner(
                width: CGFloat(truncating: widthPt)
            ).size.height
            return KotlinDouble(double: Double(h))
        }

        IosAdsBridge.shared.loadRewarded = { adUnitId, onResult in
            RewardedAd.load(with: adUnitId, request: Request()) { ad, error in
                if let error {
                    debugLog("AdsBridge: rewarded load failed unit=\(adUnitId) error=\(error.localizedDescription)")
                } else {
                    debugLog("AdsBridge: rewarded loaded unit=\(adUnitId)")
                }
                // Only overwrite on success. Assigning unconditionally threw
                // away an ad that was already loaded and ready whenever a later
                // load happened to fail.
                if let ad {
                    ad.paidEventHandler = { [weak ad] value in
                        guard let ad else { return }
                        reportAdPaid(
                            format: "rewarded",
                            adUnitId: ad.adUnitID,
                            adSource: ad.responseInfo.loadedAdNetworkResponseInfo?.adSourceName,
                            value: value
                        )
                    }
                    RewardedHolder.shared.ad = ad
                }
                onResult(KotlinBoolean(bool: ad != nil), error?.localizedDescription)
            }
        }

        IosAdsBridge.shared.showRewarded = { onShown, onRewarded, onDismissed, onFailed in
            DispatchQueue.main.async {
                guard let ad = RewardedHolder.shared.ad, let root = rootViewController() else {
                    onFailed("No rewarded ad loaded")
                    return
                }
                RewardedHolder.shared.onShown = { onShown() }
                RewardedHolder.shared.onDismissed = { onDismissed() }
                // A failure to PRESENT used to be reported through onDismissed,
                // i.e. as "the user closed the ad early" — so the chain treated
                // an SDK error as a deliberate decline, never fell through to
                // its fallbacks, and left the tap looking like it did nothing.
                RewardedHolder.shared.onFailed = { reason in onFailed(reason) }
                ad.fullScreenContentDelegate = RewardedHolder.shared
                ad.present(from: root) {
                    onRewarded()
                }
            }
        }

        IosAdsBridge.shared.loadInterstitial = { adUnitId, onResult in
            InterstitialAd.load(with: adUnitId, request: Request()) { ad, error in
                if let error {
                    debugLog("AdsBridge: interstitial load failed unit=\(adUnitId) error=\(error.localizedDescription)")
                } else {
                    debugLog("AdsBridge: interstitial loaded unit=\(adUnitId)")
                }
                // Only overwrite on success, for the same reason as rewarded:
                // a later failed load must not throw away an ad that is loaded
                // and waiting to be presented.
                if let ad {
                    ad.paidEventHandler = { [weak ad] value in
                        guard let ad else { return }
                        reportAdPaid(
                            format: "interstitial",
                            adUnitId: ad.adUnitID,
                            adSource: ad.responseInfo.loadedAdNetworkResponseInfo?.adSourceName,
                            value: value
                        )
                    }
                    InterstitialHolder.shared.ad = ad
                }
                onResult(KotlinBoolean(bool: ad != nil), error?.localizedDescription)
            }
        }

        IosAdsBridge.shared.showInterstitial = { onShown, onDismissed, onFailed in
            DispatchQueue.main.async {
                guard let ad = InterstitialHolder.shared.ad, let root = rootViewController() else {
                    onFailed("No interstitial ad loaded")
                    return
                }
                InterstitialHolder.shared.onShown = { onShown() }
                InterstitialHolder.shared.onDismissed = { onDismissed() }
                InterstitialHolder.shared.onFailed = { reason in onFailed(reason) }
                ad.fullScreenContentDelegate = InterstitialHolder.shared
                ad.present(from: root)
            }
        }

        IosAdsBridge.shared.bannerViewFactory = { adUnitId, widthPt, onAdLoaded in
            let size = anchoredAdaptiveBanner(
                width: CGFloat(truncating: widthPt)
            )
            let banner = BannerView(adSize: size)
            banner.adUnitID = adUnitId
            banner.rootViewController = rootViewController()
            // Retained for the life of the banner: GMA holds its delegate
            // weakly, so without this the observer would deallocate before the
            // first callback and every load outcome would be lost again.
            let observer = BannerLoadObserver { loaded in
                onAdLoaded(KotlinBoolean(bool: loaded))
            }
            banner.delegate = observer
            BannerObserverRegistry.shared.retain(observer, for: banner)
            banner.paidEventHandler = { [weak banner] value in
                guard let banner else { return }
                reportAdPaid(
                    format: "banner",
                    adUnitId: adUnitId,
                    adSource: banner.responseInfo?.loadedAdNetworkResponseInfo?.adSourceName,
                    value: value
                )
            }
            banner.load(Request())
            return banner
        }
    }
}

/// Reports every banner load outcome back to the shared slot and retries a
/// failed request until the banner has filled once.
///
/// The banner had no delegate at all before this: a no-fill or a network error
/// was silent, nothing retried it, and the shared slot reserved the creative's
/// height regardless — which is what rendered a blank rectangle above the
/// bottom bar. Retries are capped and back off, because a banner that cannot
/// fill usually cannot fill for a while, and hammering the request is both
/// wasted battery and an invalid-traffic risk on the account.
///
/// After the first fill every request is the SDK's own auto-refresh, at the
/// rate the ad unit sets in the AdMob console. A failed refresh leaves the
/// current creative up and the next refresh comes on schedule, so Google's
/// banner guide says not to request again; retrying here added up to four
/// requests on top of the refresh cycle after every failed refresh.
final class BannerLoadObserver: NSObject, BannerViewDelegate {
    private let onAdLoaded: (Bool) -> Void
    private var retries = 0
    private var hasFilled = false
    private static let maxRetries = 4

    init(onAdLoaded: @escaping (Bool) -> Void) {
        self.onAdLoaded = onAdLoaded
    }

    func bannerViewDidReceiveAd(_ bannerView: BannerView) {
        debugLog("AdsBridge: banner loaded unit=\(bannerView.adUnitID ?? "nil")")
        hasFilled = true
        onAdLoaded(true)
    }

    func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: Error) {
        debugLog("AdsBridge: banner failed unit=\(bannerView.adUnitID ?? "nil") error=\(error.localizedDescription)")
        onAdLoaded(false)
        guard !hasFilled else {
            debugLog("AdsBridge: banner refresh failed; the current creative stays up")
            return
        }
        guard retries < Self.maxRetries else {
            debugLog("AdsBridge: banner retries exhausted, slot stays empty")
            return
        }
        retries += 1
        // 4s, 8s, 16s, 32s.
        let delay = pow(2.0, Double(retries)) * 2.0
        DispatchQueue.main.asyncAfter(deadline: .now() + delay) { [weak bannerView] in
            // The SDK's own refresh may have filled the banner in the meantime.
            guard let bannerView, !self.hasFilled else { return }
            debugLog("AdsBridge: banner retry #\(self.retries) after \(delay)s")
            bannerView.load(Request())
        }
    }
}

/// Keeps each banner's delegate alive exactly as long as the banner itself.
/// Keyed by object identity and held weakly on the banner side so a slot that
/// goes away takes its observer with it.
final class BannerObserverRegistry {
    static let shared = BannerObserverRegistry()
    private let table = NSMapTable<BannerView, BannerLoadObserver>.weakToStrongObjects()

    func retain(_ observer: BannerLoadObserver, for banner: BannerView) {
        table.setObject(observer, forKey: banner)
    }
}

/// Retains the loaded rewarded ad and its delegate between load and present —
/// GMA holds both weakly.
final class RewardedHolder: NSObject, FullScreenContentDelegate {
    static let shared = RewardedHolder()
    var ad: RewardedAd?
    var onShown: (() -> Void)?
    var onDismissed: (() -> Void)?
    var onFailed: ((String) -> Void)?

    /// `rewarded_ad_shown` hangs off this, as `interstitial_ad_shown` does in
    /// `InterstitialHolder`: iOS has no did-present callback to wait for.
    func adWillPresentFullScreenContent(_ ad: FullScreenPresentingAd) {
        let shown = onShown
        onShown = nil
        shown?()
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        self.ad = nil
        let dismissed = onDismissed
        clearCallbacks()
        dismissed?()
    }

    func ad(
        _ ad: FullScreenPresentingAd,
        didFailToPresentFullScreenContentWithError error: Error
    ) {
        debugLog("AdsBridge: rewarded present failed error=\(error.localizedDescription)")
        self.ad = nil
        let failed = onFailed
        clearCallbacks()
        failed?(error.localizedDescription)
    }

    /// Every callback goes at once: exactly one outcome may be reported per
    /// presentation, and leaving one armed would let a later presentation fire
    /// a stale closure from the previous attempt.
    private func clearCallbacks() {
        onShown = nil
        onDismissed = nil
        onFailed = nil
    }
}

/// Retains the loaded interstitial and its delegate between load and present —
/// GMA holds both weakly. Mirrors `RewardedHolder`, including reporting a
/// presentation failure as a failure rather than as a dismissal.
final class InterstitialHolder: NSObject, FullScreenContentDelegate {
    static let shared = InterstitialHolder()
    var ad: InterstitialAd?
    var onShown: (() -> Void)?
    var onDismissed: (() -> Void)?
    var onFailed: ((String) -> Void)?

    func adWillPresentFullScreenContent(_ ad: FullScreenPresentingAd) {
        let shown = onShown
        onShown = nil
        shown?()
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        self.ad = nil
        let dismissed = onDismissed
        clearCallbacks()
        dismissed?()
    }

    func ad(
        _ ad: FullScreenPresentingAd,
        didFailToPresentFullScreenContentWithError error: Error
    ) {
        debugLog("AdsBridge: interstitial present failed error=\(error.localizedDescription)")
        self.ad = nil
        let failed = onFailed
        clearCallbacks()
        failed?(error.localizedDescription)
    }

    /// Every callback goes at once: exactly one outcome may be reported per
    /// presentation, and leaving one armed would let a later presentation fire
    /// a stale closure from the previous attempt.
    private func clearCallbacks() {
        onShown = nil
        onDismissed = nil
        onFailed = nil
    }
}

/// The standard anchored adaptive size for the screen's current orientation:
/// 50-90 pt and never more than 15% of the screen, against the large size's
/// 50-150 pt and 20%.
///
/// GMA 13 deprecates all three standard anchored helpers in favour of the
/// large ones, so this compiles with a deprecation warning on purpose: the
/// product decision (2026-09-13) is the standard size on both platforms,
/// matching Android's `getCurrentOrientationAnchoredAdaptiveBannerAdSize`.
/// If a GMA release removes these, the fallback is an inline adaptive size
/// capped at 90 pt (`inlineAdaptiveBanner(width:maxHeight:)`), not the large
/// anchored size. The orientation is read from the screen rather than through
/// the (equally deprecated) current-orientation convenience.
private func anchoredAdaptiveBanner(width: CGFloat) -> AdSize {
    let bounds = UIScreen.main.bounds
    return bounds.height >= bounds.width
        ? portraitAnchoredAdaptiveBanner(width: width)
        : landscapeAnchoredAdaptiveBanner(width: width)
}

/// Forwards one paid impression to the shared analytics event. The classic SDK
/// reports revenue per impression through `paidEventHandler`. The forward is
/// off on iOS (the iOS RemoteConfig stub returns false for
/// ADS_REVENUE_EVENTS_ENABLED), so iOS ad revenue reaches GA4 only through the
/// AdMob-Firebase link, and the iOS AdMob app (~4275073926) has to be linked
/// on its own. Turning the forward on while that link collects would count
/// every impression twice.
private func reportAdPaid(format: String, adUnitId: String, adSource: String?, value: AdValue) {
    let micros = Int64((value.value.doubleValue * 1_000_000).rounded())
    let precision: String
    switch value.precision {
    case .precise: precision = "PRECISE"
    case .estimated: precision = "ESTIMATED"
    case .publisherProvided: precision = "PUBLISHER_PROVIDED"
    default: precision = "UNKNOWN"
    }
    IosAdsBridge.shared.reportAdPaid(
        format: format,
        adUnitId: adUnitId,
        adSource: adSource,
        valueMicros: micros,
        currencyCode: value.currencyCode,
        precision: precision
    )
}
