package pl.cuyer.rusthub.ui.ads

import platform.UIKit.UIView

/**
 * Seam between the Compose ad slot and the classic Google Mobile Ads SDK,
 * which only the Swift host can see (it arrives as a CocoaPods xcframework).
 * The host assigns both closures once at startup (AdsBridge.swift); until
 * then the slot renders nothing.
 */
object IosAdsBridge {
    /**
     * Builds a loaded anchored-adaptive banner for the given ad unit and
     * width (in points). The returned view is sized by the factory; Compose
     * wraps it at [bannerHeight]'s reported height.
     */
    var bannerViewFactory: ((adUnitId: String, widthPt: Double) -> UIView)? = null

    /** Height in points of an anchored adaptive banner at the given width. */
    var bannerHeight: ((widthPt: Double) -> Double)? = null

    /**
     * Runs the UMP consent flow (info update + form when required) and
     * reports (canRequestAds, privacyOptionsRequired, error). The Swift side
     * presents from the key window's root view controller, so the
     * coordinator's `activity` parameter is ignored on iOS.
     */
    var gatherConsent: ((callback: (Boolean, Boolean, String?) -> Unit) -> Unit)? = null

    /** Presents the UMP privacy options form; reports an error or null. */
    var showPrivacyOptions: ((onDismiss: (String?) -> Unit) -> Unit)? = null

    /** Current UMP verdict without re-running the flow. */
    var consentStatus: (() -> Boolean)? = null

    /** Set by Swift once MobileAds.start's completion handler fires. */
    var isSdkStarted: Boolean = false

    /**
     * Loads a rewarded ad for the given unit; reports success or an error.
     * The host retains the loaded ad until [showRewarded] presents it.
     */
    var loadRewarded: ((adUnitId: String, onResult: (Boolean, String?) -> Unit) -> Unit)? = null

    /**
     * Presents the retained rewarded ad. onRewarded fires when the user earns
     * the reward (before dismissal); onDismissed when the ad closes;
     * onFailed when nothing is loaded or presentation fails.
     */
    var showRewarded: ((
        onRewarded: () -> Unit,
        onDismissed: () -> Unit,
        onFailed: (String) -> Unit,
    ) -> Unit)? = null
}

/**
 * Google's official iOS test banner unit. Serving it is always policy-safe;
 * swap in the real unit id from the AdMob console (app
 * ca-app-pub-4286204280518303~4275073926) once one exists for iOS.
 */
const val IOS_TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/2934735716"

/** Google's official iOS test rewarded unit — swap alongside the banner id. */
const val IOS_TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/1712485313"
