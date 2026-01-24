package pl.cuyer.rusthub.data.network.util

import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import pl.cuyer.rusthub.config.AppConfiguration

actual object NetworkConstants : KoinComponent {
    private val appConfiguration: AppConfiguration by inject()

    actual val BASE_URL: String
        get() = appConfiguration.baseUrl
}
