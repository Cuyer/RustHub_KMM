package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.logging.DEFAULT
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.BuildType
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.preferredLanguages

private fun preferredLanguageCode(): String {
    val first = (NSLocale.preferredLanguages.firstOrNull() as? String)
    return first ?: NSLocale.currentLocale.languageCode ?: "en"
}

actual class HttpClientFactory actual constructor(
    private val json: Json,
    private val authDataSource: AuthDataSource,
    private val appCheckTokenProvider: AppCheckTokenProvider,
    private val userEventController: UserEventController
) {
    actual fun create(): HttpClient {
        // Assigned right after construction; the lambda below only runs at
        // request time, for the proactive refresh in installRustHubClient.
        lateinit var client: HttpClient
        client = HttpClient(Darwin) {
            installRustHubClient(
                json = json,
                authDataSource = authDataSource,
                appCheckTokenProvider = appCheckTokenProvider,
                userEventController = userEventController,
                languageTag = ::preferredLanguageCode,
                httpClient = { client },
            )
            if (BuildType.isDebug) {
                install(Logging) {
                    logger = Logger.DEFAULT
                    level = LogLevel.HEADERS
                    sanitizeHeader { header ->
                        header == HttpHeaders.Authorization ||
                            header == APP_CHECK_HEADER ||
                            header == APP_CHECK_BYPASS_HEADER
                    }
                }
            }
        }
        return client
    }
}
