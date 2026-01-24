package pl.cuyer.rusthub.android.config

import pl.cuyer.rusthub.config.AppConfiguration
import pl.cuyer.rusthub.android.BuildConfig

class AndroidAppConfiguration : AppConfiguration {
    override val debuggable: Boolean = BuildConfig.DEBUG
    override val baseUrl: String = BuildConfig.BASE_URL
    override val privacyPolicyUrl: String = BuildConfig.PRIVACY_POLICY_URL
    override val termsUrl: String = BuildConfig.TERMS_URL
    override val useEncryptedDb: Boolean = BuildConfig.USE_ENCRYPTED_DB
}
