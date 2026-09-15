package pl.cuyer.rusthub.ui.ads

import org.koin.mp.KoinPlatform
import platform.UIKit.UIView
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.BuildType

/**
 * Seam between the Compose ad slot and the classic Google Mobile Ads SDK,
 * which only the Swift host can see (it arrives as a CocoaPods xcframework).
 * The host assigns both closures once at startup (AdsBridge.swift); until
 * then the slot renders nothing.
 */
object IosAdsBridge {
    /**
     * Builds an anchored-adaptive banner for the given ad unit and width (in
     * points) and starts loading it. The returned view is sized by the
     * factory; Compose wraps it at [bannerHeight]'s reported height.
     *
     * [onAdLoaded] reports every load outcome, not just the first: `true` once
     * a creative is on the view, `false` when the request failed. The slot must
     * stay unmounted until it is `true` — a `BannerView` with no fill draws
     * nothing, and reserving its height regardless is what put a blank
     * rectangle above the bottom bar. It fires again on each auto-refresh.
     */
    var bannerViewFactory: (
        (adUnitId: String, widthPt: Double, onAdLoaded: (Boolean) -> Unit) -> UIView
    )? = null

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
     * Called by the host from every ad's `paidEventHandler`. The event goes
     * out through the shared analytics sink, so both platforms report ad
     * revenue in the same shape. Value arrives in micros (5_000 = $0.005)
     * and precision as the SDK's enum name.
     */
    fun reportAdPaid(
        format: String,
        adUnitId: String,
        adSource: String?,
        valueMicros: Long,
        currencyCode: String,
        precision: String,
    ) {
        val koin = runCatching { KoinPlatform.getKoin() }.getOrNull() ?: return
        // Same switch as Android. RemoteConfig.ios pins it false: the classic SDK plus
        // the AdMob-Firebase link already collect revenue, so this would double it.
        if (!koin.get<RemoteConfig>().getBoolean(RemoteConfigKeys.ADS_REVENUE_EVENTS_ENABLED)) return
        val analytics = koin.get<AppAnalytics>()
        analytics.log(
            AnalyticsEvent.AdImpression(
                adFormat = format,
                adUnitId = adUnitId,
                adSource = adSource,
                valueMicros = valueMicros,
                currencyCode = currencyCode,
                precision = precision,
            ),
        )
    }

    /**
     * Loads a rewarded ad for the given unit; reports success or an error.
     * The host retains the loaded ad until [showRewarded] presents it.
     */
    var loadRewarded: ((adUnitId: String, onResult: (Boolean, String?) -> Unit) -> Unit)? = null

    /**
     * Presents the retained rewarded ad. onShown fires as the overlay is
     * presented; onRewarded when the user earns the reward; onDismissed when
     * the ad closes; onFailed when nothing is loaded or presentation fails.
     * Google's own demand reports the reward before the dismissal, but not
     * every source promises that order, so the manager settles each show into
     * one outcome (RewardedShowOutcome) instead of trusting it.
     */
    var showRewarded: ((
        onShown: () -> Unit,
        onRewarded: () -> Unit,
        onDismissed: () -> Unit,
        onFailed: (String) -> Unit,
    ) -> Unit)? = null

    /**
     * Loads an interstitial for the given unit; reports success or an error.
     * The host retains the loaded ad until [showInterstitial] presents it.
     */
    var loadInterstitial: ((adUnitId: String, onResult: (Boolean, String?) -> Unit) -> Unit)? = null

    /**
     * Presents the retained interstitial. onShown fires once the overlay is on
     * screen (the impression is counted); onDismissed when the user closes it;
     * onFailed when nothing is loaded or presentation fails. Exactly one of
     * onDismissed / onFailed runs per call — the chain needs a definite
     * outcome, and reporting a presentation error as a dismissal is the bug
     * that made the rewarded format look like a deliberate decline.
     */
    var showInterstitial: ((
        onShown: () -> Unit,
        onDismissed: () -> Unit,
        onFailed: (String) -> Unit,
    ) -> Unit)? = null
}

/**
 * Real iOS ad units (AdMob app ca-app-pub-4286204280518303~4275073926).
 * Debug builds serve Google's official test units instead — loading real
 * units during development risks invalid-traffic flags on the account.
 */
private const val IOS_BANNER_AD_UNIT_ID = "ca-app-pub-4286204280518303/4790287042"
private const val IOS_REWARDED_AD_UNIT_ID = "ca-app-pub-4286204280518303/2364750905"
private const val IOS_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-4286204280518303/3587874253"
private const val GOOGLE_TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/2934735716"
private const val GOOGLE_TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/1712485313"
private const val GOOGLE_TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/4411468910"

val iosBannerAdUnitId: String
    get() = if (BuildType.isDebug) GOOGLE_TEST_BANNER_AD_UNIT_ID else IOS_BANNER_AD_UNIT_ID

val iosRewardedAdUnitId: String
    get() = if (BuildType.isDebug) GOOGLE_TEST_REWARDED_AD_UNIT_ID else IOS_REWARDED_AD_UNIT_ID

val iosInterstitialAdUnitId: String
    get() = if (BuildType.isDebug) {
        GOOGLE_TEST_INTERSTITIAL_AD_UNIT_ID
    } else {
        IOS_INTERSTITIAL_AD_UNIT_ID
    }
