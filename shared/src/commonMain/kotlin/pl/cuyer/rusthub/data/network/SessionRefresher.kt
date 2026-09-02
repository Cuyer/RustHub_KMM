package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.auth.providers.BearerTokens
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.network.auth.accessTokenExpiresAt
import pl.cuyer.rusthub.data.network.auth.isAccessTokenStale
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.auth.model.toDomain
import pl.cuyer.rusthub.data.network.auth.model.toExpiryInstant
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AuthLogoutLogger
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.Instant

/** One `POST /auth/refresh`, reduced to what [SessionRefresher] decides on. */
internal sealed interface RefreshCallResult {
    data class Success(val tokens: TokenPairDto) : RefreshCallResult
    data class Failure(val statusCode: Int) : RefreshCallResult
}

/** Only this status means the server no longer recognises the refresh token. */
internal const val REFRESH_REVOKED_STATUS = 401

/**
 * Whether a failed refresh means the session is over ([REFRESH_REVOKED_STATUS])
 * or merely that this attempt did not get through. A 503 from a deploy, a 502
 * from the edge, a 429, or a 403 from App Check all say nothing about the
 * refresh token itself - treating them as revocation logged people out and
 * wiped their local data for an outage that was not theirs.
 */
internal fun refreshStatusRevokesSession(statusCode: Int): Boolean =
    statusCode == REFRESH_REVOKED_STATUS

/**
 * Single-flight owner of the session's token rotation, used from both bearer
 * callbacks of the Auth plugin.
 *
 * The plugin only ever refreshes *after* a 401. That made the first request of
 * a cold start - the FCM installation push - pay a guaranteed 401 whenever the
 * access token had expired while the app was closed. [tokensForRequest] reads
 * the JWT `exp` and rotates *before* sending instead, so the 401 never happens;
 * [refreshAfterUnauthorized] stays as the fallback for revocations, clock skew
 * and tokens this code cannot decode.
 *
 * Both paths run the rotation under one mutex and re-read the store inside it:
 * whoever arrives second finds the access token already replaced and reuses it
 * without a second network call. The rotation itself is [NonCancellable] -
 * the server replaces the refresh token atomically the moment it answers, so
 * a caller cancelled mid-flight (every `collectLatest` in the app does this)
 * would otherwise strand the client with a token the server no longer knows,
 * and the next refresh would log it out.
 */
internal class SessionRefresher(
    private val authDataSource: AuthDataSource,
    private val refreshCall: suspend (refreshToken: String) -> RefreshCallResult,
    private val onSessionRevoked: suspend (staleAccessToken: String) -> Unit,
    private val now: () -> Instant = { Clock.System.now() },
    private val log: (event: String, details: String) -> Unit = { _, _ -> },
    private val warn: (event: String, details: String) -> Unit = { _, _ -> },
) {
    private val mutex = Mutex()

    private sealed interface Outcome {
        data class Tokens(val tokens: BearerTokens) : Outcome
        data object Revoked : Outcome
        data class Transient(val statusCode: Int?) : Outcome
        data object NoSession : Outcome
    }

    /**
     * Tokens to attach to an outgoing request, or null when there is no usable
     * session so the Auth plugin omits the header rather than sending
     * `Bearer ` with nothing behind it.
     *
     * A transient refresh failure still returns the stale tokens: the request
     * then goes out as it always did, and the reactive path gets one more try
     * on the 401. Nothing is lost against the previous behaviour, and the
     * caller sees the server's answer rather than a synthetic one.
     */
    suspend fun tokensForRequest(): BearerTokens? {
        val user = authDataSource.getUserOnce() ?: return null
        if (user.accessToken.isBlank()) return null
        val current = user.bearerTokens()
        // Nothing to refresh with: a guest minted by a backend predating guest
        // refresh, or a logged-out row. The 401 path handles both.
        if (user.refreshToken.isNullOrBlank()) return current
        val expiresAt = accessTokenExpiresAt(user.accessToken)
        if (!isAccessTokenStale(expiresAt, now())) return current
        log(
            "http.auth.refresh_proactive",
            "exp=$expiresAt access=${AuthLogoutLogger.tokenFingerprint(user.accessToken)}",
        )
        return when (val outcome = rotate(user.accessToken)) {
            is Outcome.Tokens -> outcome.tokens
            is Outcome.Transient -> current
            Outcome.Revoked, Outcome.NoSession -> null
        }
    }

    /**
     * The reactive path: the server answered 401 to a request that carried
     * [failedAccessToken]. Null when nothing can be done - no bearer was sent,
     * there is no session, the refresh token is gone, or the attempt failed -
     * in which case the plugin hands the 401 back to the caller.
     */
    suspend fun refreshAfterUnauthorized(failedAccessToken: String?): BearerTokens? {
        // A 401 to a request that carried no bearer is not a stale token; there
        // is nothing to rotate.
        val stale = failedAccessToken ?: return null
        return when (val outcome = rotate(stale)) {
            is Outcome.Tokens -> outcome.tokens
            is Outcome.Transient, Outcome.Revoked, Outcome.NoSession -> null
        }
    }

    private suspend fun rotate(staleAccessToken: String): Outcome =
        withContext(NonCancellable) {
            mutex.withLock {
                val user = authDataSource.getUserOnce() ?: return@withLock Outcome.NoSession
                if (user.accessToken != staleAccessToken) {
                    // Someone rotated while this caller waited (or before its
                    // 401 arrived). What is stored is already newer than what
                    // failed, so retry with it instead of rotating again -
                    // every rotation invalidates the previous refresh token.
                    log("http.auth.refresh_skip_already_rotated", AuthLogoutLogger.userSnapshot(user))
                    return@withLock Outcome.Tokens(user.bearerTokens())
                }
                val refreshToken = user.refreshToken
                if (refreshToken.isNullOrBlank()) {
                    warn("http.auth.refresh_logout_trigger", "reason=missing_refresh")
                    onSessionRevoked(staleAccessToken)
                    return@withLock Outcome.Revoked
                }
                log("http.auth.refresh_request_start", "")
                val result = try {
                    refreshCall(refreshToken)
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    warn("http.auth.refresh_transient", AuthLogoutLogger.throwableSummary(e))
                    return@withLock Outcome.Transient(null)
                }
                when (result) {
                    is RefreshCallResult.Success -> {
                        persist(result.tokens, user)
                        log(
                            "http.auth.refresh_success",
                            "newAccess=${AuthLogoutLogger.tokenFingerprint(result.tokens.accessToken)}",
                        )
                        Outcome.Tokens(BearerTokens(result.tokens.accessToken, result.tokens.refreshToken))
                    }

                    is RefreshCallResult.Failure -> {
                        if (refreshStatusRevokesSession(result.statusCode)) {
                            warn("http.auth.refresh_failed_logout_trigger", "status=${result.statusCode}")
                            onSessionRevoked(staleAccessToken)
                            Outcome.Revoked
                        } else {
                            warn("http.auth.refresh_transient", "status=${result.statusCode}")
                            Outcome.Transient(result.statusCode)
                        }
                    }
                }
            }
        }

    private suspend fun persist(tokens: TokenPairDto, previous: User) {
        authDataSource.insertUser(
            email = tokens.email,
            username = tokens.username,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            obfuscatedId = tokens.obfuscatedId,
            provider = AuthProvider.valueOf(tokens.provider),
            subscribed = tokens.subscribed,
            emailConfirmed = tokens.emailConfirmed ?: previous.emailConfirmed,
            // The refresh response carries durability too, so a guest's
            // account card stops being stale between /me calls.
            accountDurability = tokens.accountDurability.toDomain(),
            anonymousExpiresAt = tokens.anonymousExpiresAt.toExpiryInstant(),
        )
    }

    private fun User.bearerTokens(): BearerTokens = BearerTokens(accessToken, refreshToken ?: "")
}
