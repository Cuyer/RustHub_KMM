package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.UnauthorizedException
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.UserStatus
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class UserSyncWorkTest {

    @Test
    fun aSignedOutDeviceOwesNothingAndAsksTheServerNothing() = runBlocking {
        // The defect this guards: the work is queued by a failed refresh and
        // kept by WorkManager until it succeeds. After a sign-out it called
        // /me with no bearer on every backoff - 401, non-fatal, retry - and
        // woke the process at two in the morning to do it again.
        val store = FakeAuthDataSource(initial = null)
        val server = FakeUserRepository(Result.Error(UnauthorizedException("401")))

        val result = UserSyncWork(server, store).run()

        assertEquals(BackgroundWorkResult.SUCCESS, result)
        assertEquals(0, server.calls)
    }

    @Test
    fun aSignOutDuringTheRequestEndsTheWorkWhateverTheServerSaid() = runBlocking {
        val store = FakeAuthDataSource(initial = user(subscribed = false))
        val server = FakeUserRepository(Result.Error(UnauthorizedException("401"))) {
            store.deleteUser()
        }

        val result = UserSyncWork(server, store).run()

        assertEquals(BackgroundWorkResult.SUCCESS, result)
        assertEquals(1, server.calls)
    }

    @Test
    fun aFailureWithALiveSessionIsRetried() = runBlocking {
        val store = FakeAuthDataSource(initial = user(subscribed = false))
        val server = FakeUserRepository(Result.Error(NetworkUnavailableException("offline")))

        assertEquals(BackgroundWorkResult.RETRY, UserSyncWork(server, store).run())
    }

    @Test
    fun theServersAnswerLandsOnTheRowAndKeepsTheStoredTokens() = runBlocking {
        val store = FakeAuthDataSource(initial = user(subscribed = false))
        val fromServer = user(subscribed = true).copy(accessToken = "", refreshToken = null)
        val server = FakeUserRepository(Result.Success(fromServer))

        val result = UserSyncWork(server, store).run()

        assertEquals(BackgroundWorkResult.SUCCESS, result)
        assertEquals(true, store.current?.subscribed)
        assertEquals("access-1", store.current?.accessToken)
        assertEquals("refresh-1", store.current?.refreshToken)
    }

    private fun user(subscribed: Boolean) = User(
        email = null,
        username = "anon-1",
        accessToken = "access-1",
        refreshToken = "refresh-1",
        obfuscatedId = "obf",
        provider = AuthProvider.ANONYMOUS,
        subscribed = subscribed,
        emailConfirmed = true,
    )

    private class FakeUserRepository(
        private val answer: Result<User>,
        private val beforeAnswering: suspend () -> Unit = {},
    ) : UserRepository {
        var calls = 0

        override fun getUser(): Flow<Result<User>> = flow {
            calls += 1
            beforeAnswering()
            emit(answer)
        }

        override fun getUserStatus(): Flow<Result<UserStatus>> = error("not used")

        override fun resendConfirmation(): Flow<Result<Unit>> = error("not used")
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
