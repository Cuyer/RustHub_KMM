package pl.cuyer.rusthub.data.network.util

import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual object NetworkConstants {
    actual val BASE_URL: String
        get() = AndroidEnvironmentConfigHolder.requireConfig().baseUrl
}
