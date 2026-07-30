package pl.cuyer.rusthub.presentation.di

data class EnvironmentConfig(
    val baseUrl: String,
    val privacyPolicyUrl: String,
    val termsUrl: String,
    val isDebug: Boolean,
    val adMobAppId: String,
    val adMobTestDeviceIds: List<String>,
    val bannerAdUnitId: String = "",
    val vkIdClientId: String = "",
    val vkIdClientSecret: String = "",
    val googleClientId: String = "",
    val rewardedAdUnitId: String = "",
    val rewardedInterstitialAdUnitId: String = "",
    val interstitialAdUnitId: String = "",
) {
    val vkAuthEnabled: Boolean
        get() = vkIdClientId.isNotBlank() && vkIdClientSecret.isNotBlank()

    val googleAuthEnabled: Boolean
        get() = googleClientId.isNotBlank()
}
