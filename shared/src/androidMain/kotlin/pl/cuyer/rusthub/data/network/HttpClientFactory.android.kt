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
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.EventListener
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.BuildType
import java.util.Locale

/**
 * OkHttp's default `maxRequestsPerHost` is 5, and every RustHub request goes to
 * one host — so 5 is the app's real concurrency limit, not a per-host guard.
 * When the backend stalls, five stuck calls hold every slot and the rest sit in
 * the dispatcher queue burning their own request timeout without ever reaching
 * the network. Raising it decouples an unrelated screen's request from whatever
 * is currently hung.
 */
private const val MAX_REQUESTS_PER_HOST = 12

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
        // Assigned right after construction; the lambda below only runs at
        // request time, for the proactive refresh in installRustHubClient.
        lateinit var client: HttpClient
        client = HttpClient(OkHttp) {
            engine {
                config {
                    // A private Dispatcher rather than mutating the one on the
                    // builder: Ktor's OkHttp engine derives every client from a
                    // shared process-wide prototype, so editing that instance
                    // would reach clients this factory does not own.
                    dispatcher(
                        Dispatcher().apply { maxRequestsPerHost = MAX_REQUESTS_PER_HOST }
                    )
                    eventListenerFactory(
                        object : EventListener.Factory {
                            override fun create(call: Call): EventListener =
                                ConnectionDiagnosticsEventListener()
                        }
                    )
                }
            }
            installRustHubClient(
                json = json,
                authDataSource = authDataSource,
                appCheckTokenProvider = appCheckTokenProvider,
                userEventController = userEventController,
                languageTag = ::currentLanguageTag,
                httpClient = { client },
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
        return client
    }
}
