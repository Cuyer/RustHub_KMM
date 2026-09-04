package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.auth.providers.BearerTokens
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import pl.cuyer.rusthub.data.network.auth.model.AccountDurabilityDto
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource

class SessionRefresherTest {

    private val now = Instant.fromEpochSeconds(1_000_000)
    private val freshAccess = jwt(exp = now + 3600.seconds)
    private val expiredAccess = jwt(exp = now - 60.seconds)

    @Test
    fun freshTokenIsSentAsIsWithoutRefreshing() = runBlocking {
        val store = FakeAuthDataSource(user(freshAccess, "refresh-1"))
        val server = FakeRefreshServer()
        val refresher = refresher(store, server)

        val tokens = refresher.tokensForRequest()

        assertEquals(freshAccess, tokens?.accessToken)
        assertEquals(0, server.calls)
    }

    @Test
    fun expiredTokenIsRotatedBeforeTheRequestGoesOut() = runBlocking {
        // The defect this guards: the first request of a cold start after the
        // access token expired always paid a 401 before anything refreshed.
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(nextAccess = "access-2", nextRefresh = "refresh-2")
        val refresher = refresher(store, server)

        val tokens = refresher.tokensForRequest()

        assertEquals("access-2", tokens?.accessToken)
        assertEquals("refresh-2", tokens?.refreshToken)
        assertEquals(1, server.calls)
        assertEquals(listOf("refresh-1"), server.presented)
        assertEquals("access-2", store.current?.accessToken)
        assertEquals("refresh-2", store.current?.refreshToken)
    }

    @Test
    fun expiredTokenWithoutARefreshTokenIsSentAndLeftToTheServer() = runBlocking {
        val store = FakeAuthDataSource(user(expiredAccess, refreshToken = null))
        val server = FakeRefreshServer()
        val refresher = refresher(store, server)

        val tokens = refresher.tokensForRequest()

        assertEquals(expiredAccess, tokens?.accessToken)
        assertEquals(0, server.calls)
    }

    @Test
    fun concurrentStaleRequestsShareOneRotation() = runBlocking {
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val gate = CompletableDeferred<Unit>()
        val server = FakeRefreshServer(nextAccess = "access-2", nextRefresh = "refresh-2", gate = gate)
        val refresher = refresher(store, server)
        val results = mutableListOf<BearerTokens?>()

        val jobs = List(3) {
            launch { results += refresher.tokensForRequest() }
        }
        // Let all three find the token stale and queue on the rotation.
        repeat(10) { yield() }
        gate.complete(Unit)
        jobs.forEach { it.join() }

        assertEquals(1, server.calls)
        assertEquals(3, results.size)
        assertTrue(results.all { it?.accessToken == "access-2" })
    }

    @Test
    fun proactiveTransientFailureStillSendsTheStaleToken() = runBlocking<Unit> {
        // A 503 during a deploy must not turn into a synthetic failure here:
        // the request goes out as it always did and the 401 path gets its turn.
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 503)
        var revoked = false
        val refresher = refresher(store, server) { revoked = true }

        val tokens = refresher.tokensForRequest()

        assertEquals(expiredAccess, tokens?.accessToken)
        assertFalse(revoked)
        assertNotNull(store.current)
    }

    @Test
    fun aTransientFailureStopsTheProactivePathRetryingOnEveryRequest() = runBlocking<Unit> {
        // The production defect: tokensForRequest runs per outgoing request, so
        // an access token that could not be rotated re-attempted the rotation
        // once per request - twelve times in one observed session against a
        // token nine hours expired, each attempt asking App Check for a token
        // it was never going to get, and each ask a Play Integrity mint.
        var nowAt = now
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 503)
        val refresher = refresher(store, server, clock = { nowAt })

        repeat(10) { refresher.tokensForRequest() }

        assertEquals(1, server.calls, "ten requests, one rotation attempt")
        assertEquals("refresh-1", store.current?.refreshToken)
    }

    @Test
    fun theProactivePathTriesAgainOnceTheBackoffWindowElapses() = runBlocking<Unit> {
        var nowAt = now
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 503)
        val refresher = refresher(store, server, clock = { nowAt })

        refresher.tokensForRequest()
        assertEquals(1, server.calls)

        nowAt += PROACTIVE_REFRESH_BACKOFF
        refresher.tokensForRequest()

        assertEquals(2, server.calls, "the backoff delays rotation, it does not end it")
    }

    @Test
    fun theBackoffDoublesWhileFailuresContinue() = runBlocking<Unit> {
        var nowAt = now
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 503)
        val refresher = refresher(store, server, clock = { nowAt })

        refresher.tokensForRequest()
        nowAt += PROACTIVE_REFRESH_BACKOFF
        refresher.tokensForRequest()
        assertEquals(2, server.calls)

        nowAt += PROACTIVE_REFRESH_BACKOFF
        refresher.tokensForRequest()
        assertEquals(2, server.calls, "the second window is twice the first")

        nowAt += PROACTIVE_REFRESH_BACKOFF
        refresher.tokensForRequest()
        assertEquals(3, server.calls)
    }

    @Test
    fun theReactivePathIsNotGatedByTheBackoff() = runBlocking<Unit> {
        // A 401 means a request actually reached the server, which is a signal
        // the proactive path never has. It is also self-limiting: no request
        // gets through, no 401 comes back.
        var nowAt = now
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 503)
        val refresher = refresher(store, server, clock = { nowAt })

        refresher.tokensForRequest()
        refresher.tokensForRequest()
        assertEquals(1, server.calls)

        assertNull(refresher.refreshAfterUnauthorized(expiredAccess))

        assertEquals(2, server.calls)
    }

    @Test
    fun aSuccessfulRotationClearsTheBackoff() = runBlocking<Unit> {
        var nowAt = now
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        // Success hands back another already-stale token, so the proactive path
        // still has something to rotate on the request after it.
        val server = FakeRefreshServer(nextAccess = expiredAccess, failWith = 503)
        val refresher = refresher(store, server, clock = { nowAt })

        refresher.tokensForRequest()
        refresher.tokensForRequest()
        assertEquals(1, server.calls, "backoff armed")

        server.failWith = null
        assertNotNull(refresher.refreshAfterUnauthorized(expiredAccess))
        assertEquals(2, server.calls)

        refresher.tokensForRequest()

        assertEquals(3, server.calls, "a rotation that worked leaves no penalty behind")
    }

    @Test
    fun rejectedRefreshTokenEndsTheSession() = runBlocking {
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(failWith = 401)
        var revokedFor: String? = null
        val refresher = refresher(store, server) { revokedFor = it }

        val tokens = refresher.refreshAfterUnauthorized(expiredAccess)

        assertNull(tokens)
        assertEquals(expiredAccess, revokedFor)
    }

    @Test
    fun transientRefreshFailuresKeepTheSession() = runBlocking {
        // The defect this guards: any non-2xx from /auth/refresh - a 502 from
        // the edge, a 503 mid-deploy, a 429 - logged the user out and wiped
        // their local data for an outage that said nothing about their token.
        for (status in listOf(403, 429, 500, 502, 503)) {
            val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
            val server = FakeRefreshServer(failWith = status)
            var revoked = false
            val refresher = refresher(store, server) { revoked = true }

            val tokens = refresher.refreshAfterUnauthorized(expiredAccess)

            assertNull(tokens, "status $status")
            assertFalse(revoked, "status $status must not revoke")
            assertEquals("refresh-1", store.current?.refreshToken, "status $status keeps tokens")
        }
    }

    @Test
    fun refreshCallExceptionKeepsTheSession() = runBlocking {
        val store = FakeAuthDataSource(user(expiredAccess, "refresh-1"))
        val server = FakeRefreshServer(throwing = IllegalStateException("socket closed"))
        var revoked = false
        val refresher = refresher(store, server) { revoked = true }

        val tokens = refresher.refreshAfterUnauthorized(expiredAccess)

        assertNull(tokens)
        assertFalse(revoked)
    }

    @Test
    fun lateUnauthorizedForAnAlreadyRotatedTokenReusesTheStoredPair() = runBlocking {
        // A request sent with the old token whose 401 lands after another
        // caller already rotated: retry with what is stored, do not rotate
        // again - every rotation invalidates the previous refresh token.
        val store = FakeAuthDataSource(user("access-2", "refresh-2"))
        val server = FakeRefreshServer()
        val refresher = refresher(store, server)

        val tokens = refresher.refreshAfterUnauthorized(failedAccessToken = "access-1")

        assertEquals("access-2", tokens?.accessToken)
        assertEquals("refresh-2", tokens?.refreshToken)
        assertEquals(0, server.calls)
    }

    @Test
    fun unauthorizedWithoutABearerDoesNotRotate() = runBlocking {
        val store = FakeAuthDataSource(user(freshAccess, "refresh-1"))
        val server = FakeRefreshServer()
        val refresher = refresher(store, server)

        assertNull(refresher.refreshAfterUnauthorized(failedAccessToken = null))
        assertEquals(0, server.calls)
    }

    @Test
    fun missingSessionSendsNoBearer() = runBlocking {
        val store = FakeAuthDataSource(initial = null)
        val refresher = refresher(store, FakeRefreshServer())

        assertNull(refresher.tokensForRequest())
        assertNull(refresher.refreshAfterUnauthorized("access-1"))
    }

    private fun refresher(
        store: FakeAuthDataSource,
        server: FakeRefreshServer,
        // `clock` stays ahead of `onRevoked` so the trailing-lambda call sites
        // below keep binding to `onRevoked`. Appending it last instead bound
        // every `refresher(store, server) { ... }` to the clock, which is what
        // stopped this file compiling; `clock` is always passed by name.
        clock: () -> Instant = { now },
        onRevoked: suspend (String) -> Unit = {},
    ) = SessionRefresher(
        authDataSource = store,
        refreshCall = server::refresh,
        onSessionRevoked = onRevoked,
        now = clock,
    )

    private fun user(accessToken: String, refreshToken: String?) = User(
        email = null,
        username = "anon-1",
        accessToken = accessToken,
        refreshToken = refreshToken,
        obfuscatedId = "obf",
        provider = AuthProvider.ANONYMOUS,
        subscribed = false,
        emailConfirmed = true,
    )

    private fun jwt(exp: Instant): String {
        val header = Base64.UrlSafe.encode("""{"alg":"HS256"}""".encodeToByteArray()).trimEnd('=')
        val payload = Base64.UrlSafe
            .encode("""{"username":"anon-1","exp":${exp.epochSeconds}}""".encodeToByteArray())
            .trimEnd('=')
        return "$header.$payload.sig"
    }

    private class FakeRefreshServer(
        private val nextAccess: String = "access-next",
        private val nextRefresh: String = "refresh-next",
        var failWith: Int? = null,
        private val throwing: Throwable? = null,
        private val gate: CompletableDeferred<Unit>? = null,
    ) {
        var calls = 0
        val presented = mutableListOf<String>()

        suspend fun refresh(refreshToken: String): RefreshCallResult {
            calls += 1
            presented += refreshToken
            gate?.await()
            throwing?.let { throw it }
            failWith?.let { return RefreshCallResult.Failure(it) }
            return RefreshCallResult.Success(
                TokenPairDto(
                    accessToken = nextAccess,
                    refreshToken = nextRefresh,
                    username = "anon-1",
                    email = null,
                    provider = AuthProvider.ANONYMOUS.name,
                    subscribed = false,
                    emailConfirmed = null,
                    obfuscatedId = "obf",
                    accountDurability = AccountDurabilityDto.PERMANENT,
                )
            )
        }
    }

    private class FakeAuthDataSource(initial: User?) : AuthDataSource {
        var current: User? = initial
            private set

        override suspend fun insertUser(
            email: String?,
            username: String,
            accessToken: String,
            refreshToken: String?,
            obfuscatedId: String?,
            provider: AuthProvider,
            subscribed: Boolean,
            emailConfirmed: Boolean,
            accountDurability: AccountDurability,
            anonymousExpiresAt: Instant?,
        ) {
            current = User(
                email = email,
                username = username,
                accessToken = accessToken,
                refreshToken = refreshToken,
                obfuscatedId = obfuscatedId,
                provider = provider,
                subscribed = subscribed,
                emailConfirmed = emailConfirmed,
                accountDurability = accountDurability,
                anonymousExpiresAt = anonymousExpiresAt,
            )
        }

        override suspend fun deleteUser() {
            current = null
        }

        /** Caches only — the fake holds nothing but the session, which stays. */
        override suspend fun clearLocalUserData() = Unit

        override fun getUser(): Flow<User?> = flowOf(current)

        override suspend fun updateEmailConfirmed(confirmed: Boolean) {
            current = current?.copy(emailConfirmed = confirmed)
        }

        override suspend fun updateSubscribed(subscribed: Boolean) {
            current = current?.copy(subscribed = subscribed)
        }

        override suspend fun getUserOnce(): User? = current
    }
}
