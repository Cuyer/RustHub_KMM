package pl.cuyer.rusthub.common

import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import pl.cuyer.rusthub.config.AppConfiguration

actual object Urls : KoinComponent {
    private val appConfiguration: AppConfiguration by inject()

    actual val PRIVACY_POLICY_URL: String
        get() = appConfiguration.privacyPolicyUrl
    actual val TERMS_URL: String
        get() = appConfiguration.termsUrl
}
