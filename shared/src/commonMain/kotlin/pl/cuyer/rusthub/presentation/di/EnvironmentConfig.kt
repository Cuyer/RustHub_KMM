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
    val vkIdClientId: String = "",
    val vkIdClientSecret: String = "",
    /**
     * True when the app is built with the `benchmark` build type used by
     * `:baselineprofile` for baseline-profile generation and macrobenchmark
     * runs. Behaviour gated by this flag (e.g. installing the App Check
     * debug provider, forcing UMP `DEBUG_GEOGRAPHY_NOT_EEA`) MUST NOT leak
     * into the shipped `release` variant.
     */
    val isBenchmark: Boolean = false,
    /**
     * Pre-registered App Check debug-secret UUID used as a fallback when no
     * value is plumbed through `Settings.System.rusthub_appcheck_debug_token`
     * by the macrobenchmark setup. Only consumed on debug / benchmark
     * variants. Always empty in release builds.
     */
    val appCheckDebugTokenFallback: String = "",
) {
    val vkAuthEnabled: Boolean
        get() = vkIdClientId.isNotBlank() && vkIdClientSecret.isNotBlank()
}
