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
     * Static Firebase App Check debug token (Android only). When non-empty,
     * the Android app pre-seeds the SharedPreferences entry that
     * `DebugAppCheckProvider` persists its secret in, so the SDK reuses this
     * value instead of generating a fresh UUID after every install.
     *
     * The Firebase Android SDK exposes no public "static debug token" API —
     * see firebase/firebase-android-sdk#5641. The seeding workaround in
     * `RustHubApplication.seedAppCheckDebugSecret` is documented in
     * `docs/baseline-profile.md`.
     *
     * Populated for the `benchmark` build type from
     * `BuildConfig.APP_CHECK_DEBUG_TOKEN`; empty for everything else.
     */
    val appCheckDebugToken: String = "",
    /**
     * When true, the Android UMP consent flow short-circuits and treats consent
     * as granted, so the onboarding screen renders without an interstitial form.
     * Used exclusively by the macrobenchmark journey for the `benchmark` build
     * type to keep the cold-start CUJ deterministic.
     */
    val skipUmpForBenchmark: Boolean = false,
) {
    val vkAuthEnabled: Boolean
        get() = vkIdClientId.isNotBlank() && vkIdClientSecret.isNotBlank()
}
