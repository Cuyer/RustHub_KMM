package pl.cuyer.rusthub.presentation.di

data class EnvironmentConfig(
    val baseUrl: String,
    val privacyPolicyUrl: String,
    val termsUrl: String,
    val isDebug: Boolean,
    val adMobAppId: String,
    val adMobTestDeviceIds: List<String>,
    val serverListNativeAdUnitId: String,
    val itemListNativeAdUnitId: String,
    val monumentListNativeAdUnitId: String,
    val serverDetailsNativeAdUnitId: String,
    val itemDetailsNativeAdUnitId: String,
    val monumentDetailsNativeAdUnitId: String,
    val serverListBannerAdUnitId: String = "",
    val itemListBannerAdUnitId: String = "",
    val monumentListBannerAdUnitId: String = "",
    val serverDetailsBannerAdUnitId: String = "",
    val itemDetailsBannerAdUnitId: String = "",
    val monumentDetailsBannerAdUnitId: String = "",
    val vkIdClientId: String = "",
    val vkIdClientSecret: String = "",
    val googleClientId: String = "",
    val rewardedAdUnitId: String = "",
) {
    val vkAuthEnabled: Boolean
        get() = vkIdClientId.isNotBlank() && vkIdClientSecret.isNotBlank()

    val googleAuthEnabled: Boolean
        get() = googleClientId.isNotBlank()
}
