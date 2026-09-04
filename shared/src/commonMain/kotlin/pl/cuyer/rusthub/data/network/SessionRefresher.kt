package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.auth.providers.BearerTokens
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
 * Least time between two proactive rotations once one has failed for a reason
 * that says nothing about the refresh token, doubling per consecutive failure
 * up to [MAX_PROACTIVE_REFRESH_BACKOFF].
 *
 * [SessionRefresher.tokensForRequest] runs on every outgoing request, so
 * without this a session whose access token cannot be rotated re-attempts the
 * rotation once per request, for as long as the app keeps making them. When
 * the blocker is App Check that is not merely wasteful: every attempt asks
 * [AppCheckPlugin] for a token, and a cold ask is a Play Integrity mint
 * against a project-wide ceiling of 27 per minute. A device that has been
 * unable to refresh for hours therefore keeps minting, which is how one stuck
 * client helps exhaust the quota for every other client - and a 429 there puts
 * the Firebase SDK's own `RetryManager` into a backoff measured in hours.
 *
 * Observed in production on 2026-09-03: one session made twelve rotation
 * attempts against an access token that had expired nine hours earlier, none
 * of which reached the wire, while the project logged its only three Play
 * Integrity quota violations of the week.
 */
internal val PROACTIVE_REFRESH_BACKOFF: Duration = 5.seconds

/** Ceiling for the doubling above. */
internal val MAX_PROACTIVE_REFRESH_BACKOFF: Duration = 5.minutes

/** Enough doublings to pass [MAX_PROACTIVE_REFRESH_BACKOFF]; keeps the shift small. */
private const val MAX_BACKOFF_DOUBLINGS = 8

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
 *
 * A rotation that fails transiently arms [PROACTIVE_REFRESH_BACKOFF], so the
 * proactive path stops re-attempting on every request while whatever blocked
 * it is still blocking it. The reactive path is never gated: it only runs when
 * a request actually reached the server and came back 401, which is both rare
 * and a strong signal. Nothing here ever ends a session over a transient
 * failure — only [REFRESH_REVOKED_STATUS] does that.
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

    /**
     * The proactive backoff: when that path may next attempt a rotation, or
     * null when it is free to, and how many transient failures in a row got it
     * there (capped at [MAX_BACKOFF_DOUBLINGS]).
     */
    private data class Backoff(
        val retryAt: Instant? = null,
        val transientFailures: Int = 0,
    )

    /**
     * Written only under [mutex]; read off it on the hot path, so a request
     * that is only going to be told "not yet" does not first queue behind the
     * in-flight attempt it would have been told to wait for. A [MutableStateFlow]
     * gives that reader an atomic snapshot of both fields at once.
     */
    private val backoff = MutableStateFlow(Backoff())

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
        // Racy by design, and harmless: rotate() re-checks under the lock, so
        // the worst this can do is let one extra caller through. Catching the
        // common case here is what keeps a backed-off session's requests off
        // the mutex entirely.
        if (isProactiveBackoffActive()) return current
        log(
            "http.auth.refresh_proactive",
            "exp=$expiresAt access=${AuthLogoutLogger.tokenFingerprint(user.accessToken)}",
        )
        return when (val outcome = rotate(user.accessToken, proactive = true)) {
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
        return when (val outcome = rotate(stale, proactive = false)) {
            is Outcome.Tokens -> outcome.tokens
            is Outcome.Transient, Outcome.Revoked, Outcome.NoSession -> null
        }
    }

    private suspend fun rotate(staleAccessToken: String, proactive: Boolean): Outcome =
        withContext(NonCancellable) {
            mutex.withLock {
                val user = authDataSource.getUserOnce() ?: return@withLock Outcome.NoSession
                if (user.accessToken != staleAccessToken) {
                    // Someone rotated while this caller waited (or before its
                    // 401 arrived). What is stored is already newer than what
                    // failed, so retry with it instead of rotating again -
                    // every rotation invalidates the previous refresh token.
                    log("http.auth.refresh_skip_already_rotated", AuthLogoutLogger.userSnapshot(user))
                    clearProactiveBackoff()
                    return@withLock Outcome.Tokens(user.bearerTokens())
                }
                if (proactive && isProactiveBackoffActive()) {
                    // A caller that got here first failed while this one waited
                    // for the lock. Its backoff is this one's too - the check
                    // in tokensForRequest ran before that failure existed.
                    return@withLock Outcome.Transient(null)
                }
                val refreshToken = user.refreshToken
                if (refreshToken.isNullOrBlank()) {
                    warn("http.auth.refresh_logout_trigger", "reason=missing_refresh")
                    clearProactiveBackoff()
                    onSessionRevoked(staleAccessToken)
                    return@withLock Outcome.Revoked
                }
                log("http.auth.refresh_request_start", "")
                val result = try {
                    refreshCall(refreshToken)
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    warn("http.auth.refresh_transient", AuthLogoutLogger.throwableSummary(e))
                    noteTransientFailure()
                    return@withLock Outcome.Transient(null)
                }
                when (result) {
                    is RefreshCallResult.Success -> {
                        persist(result.tokens, user)
                        log(
                            "http.auth.refresh_success",
                            "newAccess=${AuthLogoutLogger.tokenFingerprint(result.tokens.accessToken)}",
                        )
                        clearProactiveBackoff()
                        Outcome.Tokens(BearerTokens(result.tokens.accessToken, result.tokens.refreshToken))
                    }

                    is RefreshCallResult.Failure -> {
                        if (refreshStatusRevokesSession(result.statusCode)) {
                            warn("http.auth.refresh_failed_logout_trigger", "status=${result.statusCode}")
                            clearProactiveBackoff()
                            onSessionRevoked(staleAccessToken)
                            Outcome.Revoked
                        } else {
                            warn("http.auth.refresh_transient", "status=${result.statusCode}")
                            noteTransientFailure()
                            Outcome.Transient(result.statusCode)
                        }
                    }
                }
            }
        }

    private fun isProactiveBackoffActive(): Boolean {
        val retryAt = backoff.value.retryAt ?: return false
        return now() < retryAt
    }

    /**
     * Arm, or extend, the proactive backoff.
     *
     * Called for every transient outcome including one reached through the
     * reactive path: what failed was the rotation itself, and the proactive
     * path would fail it the same way.
     */
    private fun noteTransientFailure() {
        val armed = backoff.updateAndGet { current ->
            val failures = (current.transientFailures + 1).coerceAtMost(MAX_BACKOFF_DOUBLINGS)
            Backoff(retryAt = now() + delayFor(failures), transientFailures = failures)
        }
        val failures = armed.transientFailures
        warn("http.auth.refresh_backoff", "failures=$failures nextAttemptIn=${delayFor(failures)}")
    }

    /** Doubles per consecutive failure, from [PROACTIVE_REFRESH_BACKOFF] up to the ceiling. */
    private fun delayFor(failures: Int): Duration =
        (PROACTIVE_REFRESH_BACKOFF * (1 shl (failures - 1)))
            .coerceAtMost(MAX_PROACTIVE_REFRESH_BACKOFF)

    /**
     * Anything that produced a usable pair, or ended the session, clears it -
     * including a revocation, so that the next sign-in starts from zero rather
     * than inheriting the dead session's penalty.
     */
    private fun clearProactiveBackoff() {
        backoff.update { Backoff() }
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
