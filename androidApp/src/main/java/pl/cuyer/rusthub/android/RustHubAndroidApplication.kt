package pl.cuyer.rusthub.android

import androidx.work.Configuration
import pl.cuyer.rusthub.presentation.di.EnvironmentConfig
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.util.AutomationFlags

class RustHubAndroidApplication : RustHubApplication(), Configuration.Provider {
    override val environmentConfig: EnvironmentConfig by lazy {
        val config = EnvironmentConfig(
            baseUrl = BuildConfig.BASE_URL,
            privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL,
            termsUrl = BuildConfig.TERMS_URL,
            isDebug = BuildConfig.DEBUG,
            adMobAppId = BuildConfig.ADMOB_APP_ID,
            adMobTestDeviceIds = BuildConfig.DEBUG_ADMOB_TEST_DEVICE_IDS
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            bannerAdUnitId = BuildConfig.ADMOB_BANNER_AD_ID,
            vkIdClientId = BuildConfig.VKID_CLIENT_ID,
            vkIdClientSecret = BuildConfig.VKID_CLIENT_SECRET,
            googleClientId = BuildConfig.GOOGLE_CLIENT_ID,
            rewardedAdUnitId = BuildConfig.REWARDED_AD_UNIT_ID,
            rewardedInterstitialAdUnitId = BuildConfig.REWARDED_INTERSTITIAL_AD_UNIT,
            interstitialAdUnitId = BuildConfig.INTERSTITIAL_AD_UNIT,
        )
        if (
            AutomationFlags.isAdsEnabledForAutomation(this) ||
            AutomationFlags.isTestLabDevice(this)
        ) {
            config.withDemoAdUnits()
        } else {
            config
        }
    }

    /**
     * Point every ad unit at Google's demo units for the duration of an
     * automated run, or on a Firebase Test Lab device.
     *
     * A baseline-profile run has to *load real ads* for the ad stack to appear
     * in the profile at all, and pointing that traffic at our own units would
     * generate impressions from an emulator on a loop — exactly the pattern
     * AdMob flags as invalid traffic. The demo units are Google's documented
     * answer: they always fill (so the journey is deterministic), they never
     * bill, and they exercise the same SDK code paths.
     *
     * Test Lab is where Play's pre-launch reports run this Play-signed release,
     * and its crawler taps every control for minutes on every upload, the
     * banner's remove-ads offer and its "watch" included, with Analytics off.
     * In the week to 21 September 2026 AdMob counted 319 rewarded requests and
     * 169 filled; Analytics, which sees every real install, saw 77 and 70. That
     * gap is what the crawler looks like: rewarded only, invisible to
     * Analytics, and no impressions, only a show rate that read 9% when real
     * users' was about 23%. Google keeps its own demand away from the Test Lab
     * address ranges; the mediated networks are not told to. The demo units
     * keep the report exercising the full ad stack and our units out of it.
     *
     * The AdMob *app* ID is deliberately left alone. It is baked into the
     * manifest for UMP and passed to `MobileAds.initialize`; swapping only the
     * unit IDs is what the "Enable test ads" guide prescribes.
     * https://developers.google.com/admob/android/test-ads
     */
    private fun EnvironmentConfig.withDemoAdUnits(): EnvironmentConfig = copy(
        bannerAdUnitId = BuildConfig.TEST_ADMOB_BANNER_AD_ID,
        rewardedAdUnitId = BuildConfig.TEST_REWARDED_AD_UNIT_ID,
        rewardedInterstitialAdUnitId = BuildConfig.TEST_REWARDED_INTERSTITIAL_AD_UNIT,
        interstitialAdUnitId = BuildConfig.TEST_INTERSTITIAL_AD_UNIT,
    )

    override fun getWorkManagerConfiguration(): Configuration = super.resolvedWorkManagerConfiguration
}
