package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.SharedBuildConfig
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.network.auth.model.RefreshRequest
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.AuthLogoutLogger

/**
 * Engine-agnostic client configuration shared by the Android and iOS
 * [HttpClientFactory] actuals. Platform factories only choose the engine,
 * debug logging, and the Accept-Language source.
 */
internal fun HttpClientConfig<*>.installRustHubClient(
    json: Json,
    authDataSource: AuthDataSource,
    appCheckTokenProvider: AppCheckTokenProvider,
    userEventController: UserEventController,
    languageTag: () -> String,
) {
    val invalidator = SessionInvalidator(authDataSource, userEventController)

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
                // Return null when there is no usable session so the
                // Auth plugin skips the Authorization header rather
                // than emitting `Bearer ` with a blank access token.
                // Anonymous users have no refresh token by design
                // (see thedome AuthService.registerAnonymous: refresh
                // is persisted as null); the `refreshTokens` branch
                // that checks `currentRefresh.isNullOrBlank()` is the
                // intended path for that case, so we keep the empty
                // string for refresh and only gate on access.
                val user = authDataSource.getUserOnce() ?: return@loadTokens null
                val access = user.accessToken
                if (access.isBlank()) return@loadTokens null
                BearerTokens(access, user.refreshToken ?: "")
            }
            refreshTokens {
                // Concurrent 401s are deduplicated by the Auth plugin
                // itself: only the first request runs this callback,
                // the rest wait for its result and retry with the new
                // tokens, so no extra single-flight guard is needed.
                val failedAccessToken = bearerAccessToken(
                    response.call.request.headers[HttpHeaders.Authorization]
                )
                AuthLogoutLogger.debug(
                    event = "http.auth.refresh_triggered",
                    details = "path=${response.call.request.url.encodedPath} " +
                        "status=${response.status.value} " +
                        "failedAccess=${AuthLogoutLogger.tokenFingerprint(failedAccessToken)}"
                )
                val user = authDataSource.getUserOnce()
                val oldRefresh = oldTokens?.refreshToken
                val currentRefresh = user?.refreshToken
                AuthLogoutLogger.debug(
                    event = "http.auth.refresh_current_user",
                    details = AuthLogoutLogger.userSnapshot(user)
                )
                if (user != null &&
                    !currentRefresh.isNullOrBlank() &&
                    currentRefresh != oldRefresh
                ) {
                    AuthLogoutLogger.debug(
                        event = "http.auth.refresh_skip_stale_old_tokens",
                        details = "current session already changed"
                    )
                    return@refreshTokens BearerTokens(user.accessToken, currentRefresh)
                }

                if (user?.provider?.isAnonymous == true || currentRefresh.isNullOrBlank()) {
                    AuthLogoutLogger.warn(
                        event = "http.auth.refresh_logout_trigger",
                        details = "reason=${if (user?.provider?.isAnonymous == true) "anonymous" else "missing_refresh"}"
                    )
                    invalidator.logoutIfCurrent(failedAccessToken, "http.auth.logoutOnce")
                    return@refreshTokens null
                }

                AuthLogoutLogger.debug("http.auth.refresh_request_start")
                val refreshResponse = client.post("auth/refresh") {
                    markAsRefreshTokenRequest()
                    contentType(ContentType.Application.Json)
                    setBody(RefreshRequest(currentRefresh))
                }
                AuthLogoutLogger.debug(
                    event = "http.auth.refresh_response",
                    details = "status=${refreshResponse.status.value}"
                )

                if (refreshResponse.status.isSuccess()) {
                    val newTokens: TokenPairDto = refreshResponse.body()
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
                    AuthLogoutLogger.debug(
                        event = "http.auth.refresh_success",
                        details = "newAccess=${AuthLogoutLogger.tokenFingerprint(newTokens.accessToken)}"
                    )
                    BearerTokens(newTokens.accessToken, newTokens.refreshToken)
                } else {
                    AuthLogoutLogger.warn(
                        event = "http.auth.refresh_failed_logout_trigger",
                        details = "status=${refreshResponse.status.value}"
                    )
                    invalidator.logoutIfCurrent(failedAccessToken, "http.auth.logoutOnce")
                    null
                }
            }
            sendWithoutRequest { request ->
                shouldSendBearerToken(request.url.encodedPath)
            }
        }
    }

    install(HttpDiagnosticsPlugin)

    install(AppCheckPlugin) {
        provider = appCheckTokenProvider
        // Populated via the RUSTHUB_APPCHECK_BYPASS_TOKEN Gradle
        // property/env var only. It is empty by default. When non-blank,
        // the plugin replaces Firebase App Check (and the Play
        // Integrity round-trip behind it) with a shared-secret
        // header the backend recognises. Used exclusively for
        // benchmark / baseline-profile builds.
        bypassToken = SharedBuildConfig.APP_CHECK_BYPASS_TOKEN
    }

    install(ForbiddenResponsePlugin) {
        sessionInvalidator = invalidator
    }

    installRustHubNetworkResilience()

    defaultRequest {
        url(NetworkConstants.BASE_URL)
        header(HttpHeaders.AcceptLanguage, languageTag())
        contentType(ContentType.Application.Json)
    }
}
