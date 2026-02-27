package pl.cuyer.rusthub.common

import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual object Urls {
    private val config
        get() = AndroidEnvironmentConfigHolder.requireConfig()

    actual val PRIVACY_POLICY_URL: String
        get() = config.privacyPolicyUrl

    actual val TERMS_URL: String
        get() = config.termsUrl
}
