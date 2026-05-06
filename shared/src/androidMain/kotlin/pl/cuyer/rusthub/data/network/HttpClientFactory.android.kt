package pl.cuyer.rusthub.data.network

import androidx.appcompat.app.AppCompatDelegate
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.SharedBuildConfig
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.network.auth.model.RefreshRequest
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.BuildType
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.TokenRefresher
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
    private val tokenRefresher: TokenRefresher,
    private val userEventController: UserEventController
)  {
    private val refreshRunner = MutexSharedDeferred<BearerTokens?>()
    private val deleteRunner = MutexSharedDeferred<Unit>()
    actual fun create(): HttpClient {
        return HttpClient(OkHttp) {
            install(ContentEncoding) {
                gzip(1.0f)
                deflate(0.9f)
            }

            install(ContentNegotiation) {
                json(json)
            }
            install(Auth) {
                bearer {
                    cacheTokens = false
                    loadTokens {
                        authDataSource.getUserOnce()?.let {
                            BearerTokens(it.accessToken, it.refreshToken ?: "")
                        }
                    }
                    refreshTokens {
                        refreshRunner.run {
                            val failedAccessToken = bearerAccessToken(
                                response.call.request.headers[HttpHeaders.Authorization]
                            )
                            val user = authDataSource.getUserOnce()
                            val oldRefresh = oldTokens?.refreshToken
                            val currentRefresh = user?.refreshToken
                            if (user != null &&
                                !currentRefresh.isNullOrBlank() &&
                                currentRefresh != oldRefresh
                            ) {
                                return@run BearerTokens(user.accessToken, currentRefresh)
                            }

                            if (user?.provider?.isAnonymous == true || currentRefresh.isNullOrBlank()) {
                                logoutOnce(failedAccessToken)
                                return@run null
                            }

                            val response = client.post("${NetworkConstants.BASE_URL}auth/refresh") {
                                markAsRefreshTokenRequest()
                                contentType(ContentType.Application.Json)
                                setBody(RefreshRequest(currentRefresh))
                            }

                            if (response.status.isSuccess()) {
                                val newTokens: TokenPairDto = response.body()
                                val confirmed = newTokens.emailConfirmed
                                    ?: authDataSource.getUserOnce()?.emailConfirmed
                                    ?: false
                                authDataSource.insertUser(
                                    email = newTokens.email,
                                    username = newTokens.username,
                                    accessToken = newTokens.accessToken,
                                    refreshToken = newTokens.refreshToken,
                                    obfuscatedId = newTokens.obfuscatedId,
                                    provider = AuthProvider.valueOf(newTokens.provider),
                                    subscribed = newTokens.subscribed,
                                    emailConfirmed = confirmed
                                )
                                BearerTokens(newTokens.accessToken, newTokens.refreshToken)
                            } else {
                                logoutOnce(failedAccessToken)
                                null
                            }
                        }
                    }
                    sendWithoutRequest { request ->
                        shouldSendBearerToken(request.url.encodedPath)
                    }
                }
            }
            if (BuildType.isDebug) {
                install(Logging) {
                    logger = Logger.SIMPLE
                    level = LogLevel.ALL
                }
            }

            install(AppCheckPlugin) {
                provider = appCheckTokenProvider
                // Populated via the RUSTHUB_APPCHECK_BYPASS_TOKEN Gradle
                // property/env var only — empty by default. When non-blank,
                // the plugin replaces Firebase App Check (and the Play
                // Integrity round-trip behind it) with a shared-secret
                // header the backend recognises. Used exclusively for
                // benchmark / baseline-profile builds.
                bypassToken = SharedBuildConfig.APP_CHECK_BYPASS_TOKEN
            }

            install(CrashReportingPlugin)

            install(ForbiddenResponsePlugin) {
                authDataSource = this@HttpClientFactory.authDataSource
                userEventController = this@HttpClientFactory.userEventController
            }

            installRustHubNetworkResilience()

            defaultRequest {
                header("Accept-Language", currentLanguageTag())
                contentType(ContentType.Application.Json)
            }
        }

    }

    private suspend fun logoutOnce(failedAccessToken: String?) {
        try {
            deleteRunner.run {
                val currentUser = authDataSource.getUserOnce() ?: return@run
                if (failedAccessToken != currentUser.accessToken) {
                    return@run
                }
                authDataSource.deleteUser()
                withContext(Dispatchers.Main.immediate) {
                    userEventController.sendEvent(UserEvent.LoggedOut)
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
        }
    }

}
