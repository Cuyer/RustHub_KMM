package pl.cuyer.rusthub.common

import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual object Urls {
    actual val PRIVACY_POLICY_URL: String
        get() = AndroidEnvironmentConfigHolder.requireConfig().privacyPolicyUrl
    actual val TERMS_URL: String
        get() = AndroidEnvironmentConfigHolder.requireConfig().termsUrl
}
