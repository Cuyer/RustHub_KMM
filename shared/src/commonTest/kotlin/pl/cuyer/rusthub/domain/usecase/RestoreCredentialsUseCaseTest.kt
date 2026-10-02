package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.TokenPair
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.NoRestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialChallenge
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialPayload
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class RestoreCredentialsUseCaseTest {
    @Test
    fun existingSessionIsNeverReplacedByARestoreKey() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.auth.current.value = user("existing")
        assertFalse(fixture.useCase.restoreSession())
        assertEquals(0, fixture.repository.authenticationStarts)
        assertEquals("existing", fixture.auth.current.value?.username)
    }

    @Test
    fun verifiedRestorePersistsTheCompleteSession() = runBlocking<Unit> {
        val fixture = Fixture()
        assertTrue(fixture.useCase.restoreSession())
        assertEquals("restored", fixture.auth.current.value?.username)
        assertEquals("access", fixture.auth.current.value?.accessToken)
        assertEquals("refresh", fixture.auth.current.value?.refreshToken)
        assertTrue(fixture.auth.current.value!!.subscribed)
    }

    @Test
    fun explicitLogoutSuppressionPreventsEvenStartingAuthentication() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.store.clear()
        assertFalse(fixture.useCase.restoreSession())
        assertEquals(0, fixture.repository.authenticationStarts)
        assertNull(fixture.auth.current.value)
    }

    @Test
    fun providerWithNoKeyKeepsNormalOnboarding() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.store.proof = null
        assertFalse(fixture.useCase.restoreSession())
        assertEquals(0, fixture.repository.authenticationFinishes)
        assertNull(fixture.auth.current.value)
    }

    @Test
    fun loginDuringVerificationWinsOverRestore() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.repository.beforeAuthenticationFinishes = { fixture.auth.current.value = user("new") }
        assertFalse(fixture.useCase.restoreSession())
        assertEquals("new", fixture.auth.current.value?.username)
    }

    @Test
    fun interruptedRegistrationDoesNotMarkAKeyAsSynced() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.auth.current.value = user("existing")
        fixture.repository.beforeRegistrationFinishes = { error("network unavailable") }
        fixture.useCase.ensureKey()
        assertNull(fixture.store.registered)
    }

    @Test
    fun clearDuringUploadPreventsStaleRegistrationFromReactivatingAKey() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.auth.current.value = user("existing")
        fixture.repository.beforeRegistrationFinishes = { fixture.store.clear() }
        fixture.useCase.ensureKey()
        assertNull(fixture.store.registered)
        assertFalse(fixture.store.allowed)
    }

    @Test
    fun aSyncedKeySkipsRegistrationNetworkAndProviderWork() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.auth.current.value = user("existing")
        fixture.store.registered = "account"
        fixture.useCase.ensureKey()
        assertEquals(0, fixture.repository.registrationStarts)
    }

    @Test
    fun cancellationNeverBecomesAnAuthenticationFailure() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.repository.beforeAuthenticationFinishes = { throw CancellationException() }
        assertFailsWith<CancellationException> { fixture.useCase.restoreSession() }
        assertNull(fixture.auth.current.value)
    }

    private class Fixture {
        val auth = MemoryAuth()
        val store = MemoryStore()
        val repository = MemoryRepository()
        val useCase = RestoreCredentialsUseCase(repository, store, auth)
    }

    private class MemoryStore : RestoreCredentialStore by NoRestoreCredentialStore {
        override val isSupported = true
        override val packageName = "pl.cuyer.rusthub.android"
        var allowed = true
        var registered: String? = null
        private var generation = 0L
        var proof: RestoreCredentialPayload? = RestoreCredentialPayload("{}", 0)
        override suspend fun shouldRestore() = allowed
        override suspend fun isRegistered(accountId: String) = registered == accountId
        override suspend fun create(accountId: String, requestJson: String) =
            RestoreCredentialPayload("{}", generation)
        override suspend fun retrieve(requestJson: String) = proof
        override suspend fun markRegistered(accountId: String, generation: Long): Boolean {
            if (generation != this.generation) return false
            registered = accountId
            allowed = true
            return true
        }
        override suspend fun acceptRestoredSession(accountId: String, generation: Long) =
            allowed && generation == this.generation
        override suspend fun clear() { generation++; allowed = false; registered = null }
    }

    private class MemoryRepository : RestoreCredentialsRepository {
        var authenticationStarts = 0
        var authenticationFinishes = 0
        var registrationStarts = 0
        var beforeAuthenticationFinishes: suspend () -> Unit = {}
        var beforeRegistrationFinishes: suspend () -> Unit = {}
        override suspend fun beginRegistration(packageName: String): RestoreCredentialChallenge {
            registrationStarts++
            return RestoreCredentialChallenge("registration", "{}")
        }
        override suspend fun finishRegistration(challengeId: String, responseJson: String) {
            beforeRegistrationFinishes()
        }
        override suspend fun beginAuthentication(packageName: String): RestoreCredentialChallenge {
            authenticationStarts++
            return RestoreCredentialChallenge("authentication", "{}")
        }
        override suspend fun finishAuthentication(challengeId: String, responseJson: String): TokenPair {
            authenticationFinishes++
            beforeAuthenticationFinishes()
            return TokenPair("access", "refresh", "restored", null, AuthProvider.GOOGLE,
                subscribed = true, emailConfirmed = true, obfuscatedId = "account")
        }
    }

    private class MemoryAuth : AuthDataSource {
        val current = MutableStateFlow<User?>(null)
        override fun getUser() = current
        override suspend fun getUserOnce() = current.value
        override suspend fun deleteUser() { current.value = null }
        override suspend fun clearLocalUserData() = Unit
        override suspend fun updateEmailConfirmed(confirmed: Boolean) = Unit
        override suspend fun updateSubscribed(subscribed: Boolean) = Unit
        override suspend fun insertUser(
            email: String?, username: String, accessToken: String, refreshToken: String?,
            obfuscatedId: String?, provider: AuthProvider, subscribed: Boolean,
            emailConfirmed: Boolean, accountDurability: AccountDurability, anonymousExpiresAt: Instant?,
        ) {
            current.value = User(email, username, accessToken, refreshToken, obfuscatedId,
                provider, subscribed, emailConfirmed, accountDurability, anonymousExpiresAt)
        }
    }

    private companion object {
        fun user(username: String) = User(null, username, "access", "refresh", "account",
            AuthProvider.GOOGLE, subscribed = false, emailConfirmed = true)
    }
}
