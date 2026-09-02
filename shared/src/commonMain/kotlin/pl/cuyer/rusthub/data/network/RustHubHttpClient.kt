package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.SharedBuildConfig
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.network.auth.model.RefreshRequest
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.AuthLogoutLogger

/**
 * Engine-agnostic client configuration shared by the Android and iOS
 * [HttpClientFactory] actuals. Platform factories only choose the engine,
 * debug logging, and the Accept-Language source.
 *
 * @param httpClient the client being configured, resolved lazily: the
 *   proactive refresh in `loadTokens` has no `client` parameter the way
 *   `refreshTokens` does, and the rotation must go through this same client
 *   so it carries App Check, the base URL and the resilience settings.
 */
internal fun HttpClientConfig<*>.installRustHubClient(
    json: Json,
    authDataSource: AuthDataSource,
    appCheckTokenProvider: AppCheckTokenProvider,
    userEventController: UserEventController,
    languageTag: () -> String,
    httpClient: () -> HttpClient,
) {
    val invalidator = SessionInvalidator(authDataSource, userEventController)
    val refresher = SessionRefresher(
        authDataSource = authDataSource,
        refreshCall = { refreshToken ->
            val response = httpClient().post("auth/refresh") {
                // What `markAsRefreshTokenRequest()` does inside `refreshTokens`:
                // keeps the Auth plugin from treating a 401 to this call as a
                // reason to refresh again.
                attributes.put(AuthCircuitBreaker, Unit)
                contentType(ContentType.Application.Json)
                setBody(RefreshRequest(refreshToken))
            }
            AuthLogoutLogger.debug(
                event = "http.auth.refresh_response",
                details = "status=${response.status.value}"
            )
            if (response.status.isSuccess()) {
                RefreshCallResult.Success(response.body())
            } else {
                RefreshCallResult.Failure(response.status.value)
            }
        },
        onSessionRevoked = { staleAccessToken ->
            invalidator.logoutIfCurrent(staleAccessToken, "http.auth.logoutOnce")
        },
        log = { event, details -> AuthLogoutLogger.debug(event, details) },
        warn = { event, details -> AuthLogoutLogger.warn(event, details) },
    )

    install(ContentEncoding) {
        gzip(1.0f)
        deflate(0.9f)
    }

    install(ContentNegotiation) {
        json(json)
    }

    install(Auth) {
        // A 401 from an endpoint that authenticates by body (wrong password,
        // rejected refresh token) is the answer, not a stale bearer. Without
        // this the plugin re-sent every failed login a second time - with a
        // guest's bearer attached, when one existed.
        reAuthorizeOnResponse { response ->
            response.status == HttpStatusCode.Unauthorized &&
                shouldSendBearerToken(response.call.request.url.encodedPath)
        }
        bearer {
            // The secure store is the cache; `loadTokens` runs per request so a
            // rotation persisted by anyone is what the next request sends.
            cacheTokens = false
            // The server rotates the refresh token atomically as it answers.
            // A caller cancelled mid-refresh (every `collectLatest` in the app)
            // would otherwise drop that answer and keep a token the server no
            // longer knows - and be logged out on the next refresh.
            nonCancellableRefresh = true
            loadTokens {
                // Null when there is no usable session so the Auth plugin
                // skips the Authorization header rather than emitting
                // `Bearer ` with a blank access token. When the stored token
                // is expired, or within ACCESS_TOKEN_REFRESH_SKEW of it, the
                // refresher rotates first and this returns the new pair - so
                // the first request after a long pause no longer pays a 401.
                refresher.tokensForRequest()
            }
            refreshTokens {
                // Concurrent 401s are deduplicated by the Auth plugin itself;
                // late ones (sent with the old token, answered after the
                // rotation) are caught by the refresher, which sees the
                // stored access token already differs from the failed one.
                val failedAccessToken = bearerAccessToken(
                    response.call.request.headers[HttpHeaders.Authorization]
                )
                AuthLogoutLogger.debug(
                    event = "http.auth.refresh_triggered",
                    details = "path=${response.call.request.url.encodedPath} " +
                        "status=${response.status.value} " +
                        "failedAccess=${AuthLogoutLogger.tokenFingerprint(failedAccessToken)}"
                )
                // Anonymity is deliberately NOT a veto. Guests are issued
                // refresh tokens like everyone else, and vetoing on provider
                // would log them out - wiping all local data - while holding
                // a perfectly good token. Only a 401 from /auth/refresh ends
                // a session; any other failure keeps it and hands the
                // original 401 back to the caller.
                refresher.refreshAfterUnauthorized(failedAccessToken)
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
