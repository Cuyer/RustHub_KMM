package pl.cuyer.rusthub.data.local.auth

import com.google.firebase.crashlytics.FirebaseCrashlytics
import database.UserEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.common.Constants
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.network.SessionInvalidator
import pl.cuyer.rusthub.database.AuthDao
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.usecase.DeleteAccountUseCase
import pl.cuyer.rusthub.domain.usecase.LogoutUserUseCase
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Exercises the production deletion/invalidation path; external services and DAO storage are controlled. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AuthRestoreLifecycleTest {
    @Before
    fun disableTelemetry() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun restoreTelemetryFactory() { unmockkStatic(FirebaseCrashlytics::class) }

    @Test
    fun successfulLogoutClearsTheRestoreKeyAndStoredSession() = runBlocking<Unit> {
        val fixture = Fixture()
        val repository = mockk<AuthRepository>()
        every { repository.logout() } returns flowOf(Result.Success(Unit))

        assertIs<Result.Success<Unit>>(LogoutUserUseCase(repository, fixture.auth)().first())

        coVerify(exactly = 1) { fixture.restore.clear() }
        assertNull(fixture.row)
        assertNull(fixture.tokens)
    }

    @Test
    fun accountDeletionAlsoClearsTheRestoreKey() = runBlocking<Unit> {
        val fixture = Fixture()
        val repository = mockk<AuthRepository>()
        every { repository.deleteAccount("password") } returns flowOf(Result.Success(Unit))

        assertIs<Result.Success<Unit>>(DeleteAccountUseCase(repository, fixture.auth)("password").first())

        coVerify(exactly = 1) { fixture.restore.clear() }
        assertNull(fixture.tokens)
    }

    @Test
    fun currentSessionRevocationClearsItsRestoreKey() = runBlocking<Unit> {
        val fixture = Fixture()

        SessionInvalidator(fixture.auth, UserEventController).logoutIfCurrent("access", "test.revocation")

        coVerify(exactly = 1) { fixture.restore.clear() }
        assertNull(fixture.row)
        assertNull(fixture.tokens)
    }

    @Test
    fun staleRevocationDoesNotClearANewerSessionsKey() = runBlocking<Unit> {
        val fixture = Fixture()

        SessionInvalidator(fixture.auth, UserEventController).logoutIfCurrent("old-access", "test.stale")

        coVerify(exactly = 0) { fixture.restore.clear() }
        assertEquals("access", fixture.tokens?.accessToken)
    }

    @Test
    fun unavailableCredentialProviderDoesNotPreventLocalLogout() = runBlocking<Unit> {
        val fixture = Fixture()
        coEvery { fixture.restore.clear() } throws IllegalStateException("provider unavailable")

        fixture.auth.deleteUser()

        coVerify(exactly = 1) { fixture.restore.clear() }
        assertNull(fixture.row)
        assertNull(fixture.tokens)
    }

    @Test
    fun sameNamedDifferentAccountClearsThePreviousOwnersKey() = runBlocking<Unit> {
        val fixture = Fixture()

        fixture.signIn("source", "different-account")

        coVerify(exactly = 1) { fixture.restore.clear() }
        assertEquals("different-account", fixture.tokens?.obfuscatedId)
    }

    @Test
    fun ordinaryTokenRotationPreservesTheRegisteredRestoreKey() = runBlocking<Unit> {
        val fixture = Fixture()

        fixture.signIn("source", "account")

        coVerify(exactly = 0) { fixture.restore.clear() }
        assertEquals("new-access", fixture.tokens?.accessToken)
    }

    private class Fixture {
        var row: UserEntity? = UserEntity(Constants.DEFAULT_KEY, null, "source", "GOOGLE")
        var tokens: SecureTokens? = SecureTokens("access", "refresh", "account")
        val restore = mockk<RestoreCredentialStore>(relaxed = true)
        private val dao = mockk<AuthDao>(relaxed = true)
        private val db = mockk<RustHubDatabase>()
        private val secure = object : SecureTokenStorage {
            override suspend fun save(tokens: SecureTokens) { this@Fixture.tokens = tokens }
            override suspend fun load() = tokens
            override suspend fun clear() { tokens = null }
        }
        private val raids = mockk<RaidDataSource>(relaxed = true)

        init {
            every { db.authDao() } returns dao
            coEvery { dao.getUser() } answers { row }
            coEvery { dao.upsertUser(any()) } coAnswers { row = firstArg() }
            coEvery { dao.deleteUser() } coAnswers { row = null }
            every { raids.observeRaids() } returns flowOf(emptyList())
        }

        val auth = AuthDataSourceImpl(db, mockk(relaxed = true), secure,
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true), raids,
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), restore, mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true))

        suspend fun signIn(username: String, accountId: String) = auth.insertUser(
            email = null, username = username, accessToken = "new-access", refreshToken = "new-refresh",
            obfuscatedId = accountId, provider = AuthProvider.GOOGLE, subscribed = false,
            emailConfirmed = true, accountDurability = AccountDurability.Unknown, anonymousExpiresAt = null,
        )
    }
}
