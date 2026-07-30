package pl.cuyer.rusthub.data.network

import androidx.appcompat.app.AppCompatDelegate
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.BuildType
import java.util.Locale

private fun currentLanguageTag(): String {
    val locale = runCatching {
        AppCompatDelegate.getApplicationLocales().takeIf { !it.isEmpty }?.get(0)
    }.getOrNull()
    return (locale ?: Locale.getDefault()).toLanguageTag()
}

actual class HttpClientFactory actual constructor(
    private val json: Json,
    private val authDataSource: AuthDataSource,
    private val appCheckTokenProvider: AppCheckTokenProvider,
    private val userEventController: UserEventController
) {
    actual fun create(): HttpClient {
        return HttpClient(OkHttp) {
            installRustHubClient(
                json = json,
                authDataSource = authDataSource,
                appCheckTokenProvider = appCheckTokenProvider,
                userEventController = userEventController,
                languageTag = ::currentLanguageTag,
            )
            if (BuildType.isDebug) {
                install(Logging) {
                    logger = Logger.SIMPLE
                    level = LogLevel.ALL
                    sanitizeHeader { header ->
                        header == HttpHeaders.Authorization ||
                            header == APP_CHECK_HEADER ||
                            header == APP_CHECK_BYPASS_HEADER
                    }
                }
            }
        }
    }
}
