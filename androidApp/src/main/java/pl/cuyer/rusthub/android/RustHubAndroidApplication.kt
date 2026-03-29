package pl.cuyer.rusthub.android

import androidx.work.Configuration
import pl.cuyer.rusthub.presentation.di.EnvironmentConfig
import pl.cuyer.rusthub.presentation.di.RustHubApplication

class RustHubAndroidApplication : RustHubApplication(), Configuration.Provider {
    override val environmentConfig = EnvironmentConfig(
        baseUrl = BuildConfig.BASE_URL,
        privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL,
        termsUrl = BuildConfig.TERMS_URL,
        useEncryptedDb = BuildConfig.USE_ENCRYPTED_DB,
        isDebug = BuildConfig.DEBUG,
    )

    override fun getWorkManagerConfiguration(): Configuration = super.resolvedWorkManagerConfiguration
}
