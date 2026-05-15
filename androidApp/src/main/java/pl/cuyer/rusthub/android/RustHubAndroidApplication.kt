package pl.cuyer.rusthub.android

import androidx.work.Configuration
import pl.cuyer.rusthub.presentation.di.EnvironmentConfig
import pl.cuyer.rusthub.presentation.di.RustHubApplication

class RustHubAndroidApplication : RustHubApplication(), Configuration.Provider {
    override val environmentConfig = EnvironmentConfig(
        baseUrl = BuildConfig.BASE_URL,
        privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL,
        termsUrl = BuildConfig.TERMS_URL,
        isDebug = BuildConfig.DEBUG,
        adMobAppId = BuildConfig.ADMOB_APP_ID,
        adMobTestDeviceIds = BuildConfig.DEBUG_ADMOB_TEST_DEVICE_IDS
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        serverListNativeAdUnitId = BuildConfig.SERVER_LIST_ADMOB_NATIVE_AD_ID,
        itemListNativeAdUnitId = BuildConfig.ITEM_LIST_ADMOB_NATIVE_AD_ID,
        monumentListNativeAdUnitId = BuildConfig.MONUMENT_LIST_ADMOB_NATIVE_AD_ID,
        serverDetailsNativeAdUnitId = BuildConfig.SERVER_DETAILS_ADMOB_NATIVE_AD_ID,
        itemDetailsNativeAdUnitId = BuildConfig.ITEM_DETAILS_ADMOB_NATIVE_AD_ID,
        monumentDetailsNativeAdUnitId = BuildConfig.MONUMENT_DETAILS_ADMOB_NATIVE_AD_ID,
        serverListBannerAdUnitId = BuildConfig.SERVER_LIST_ADMOB_BANNER_AD_ID,
        itemListBannerAdUnitId = BuildConfig.ITEM_LIST_ADMOB_BANNER_AD_ID,
        monumentListBannerAdUnitId = BuildConfig.MONUMENT_LIST_ADMOB_BANNER_AD_ID,
        serverDetailsBannerAdUnitId = BuildConfig.SERVER_DETAILS_ADMOB_BANNER_AD_ID,
        itemDetailsBannerAdUnitId = BuildConfig.ITEM_DETAILS_ADMOB_BANNER_AD_ID,
        monumentDetailsBannerAdUnitId = BuildConfig.MONUMENT_DETAILS_ADMOB_BANNER_AD_ID,
        vkIdClientId = BuildConfig.VKID_CLIENT_ID,
        vkIdClientSecret = BuildConfig.VKID_CLIENT_SECRET,
        googleClientId = BuildConfig.GOOGLE_CLIENT_ID,
        rewardedAdUnitId = BuildConfig.REWARDED_AD_UNIT_ID,
    )

    override fun getWorkManagerConfiguration(): Configuration = super.resolvedWorkManagerConfiguration
}
