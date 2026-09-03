@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.user
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class GetProStatusUseCaseTest {

    @Test
    fun readsTheVerdictOffTheBackendFlag() = runBlocking {
        val store = FakeAuthDataSource(user(subscribed = true))

        assertEquals(ProStatus.PRO, proStatus(store).invoke().first())

        store.emit(user(subscribed = false))
        assertEquals(ProStatus.FREE, proStatus(store).invoke().first())

        store.emit(null)
        assertEquals(ProStatus.UNKNOWN, proStatus(store).invoke().first())
    }

    @Test
    fun openingSettingsCanNoLongerClearTheBackendFlag() = runBlocking {
        // Regression guard. Settings used to derive `subscribed` from the
        // RevenueCat snapshot and persist it through SetSubscribedUseCase.
        // The first emission of its user flow always carries a null snapshot,
        // so merely opening the screen wrote `subscribed = false` over the
        // server's answer — on the very row every gate and the ad suppression
        // read. The screen now reads this use case instead, and a read is a
        // read: no write may reach the data source.
        val store = FakeAuthDataSource(user(subscribed = true))

        assertEquals(ProStatus.PRO, proStatus(store).invoke().first())

        assertEquals(0, store.updateSubscribedCalls, "reading PRO status must not write it")
        assertTrue(store.current?.subscribed == true, "the backend flag survives the read")
    }

    @Test
    fun followsTheRowWhenTheBackendChangesItsMind() = runBlocking {
        // A `/me` refresh revoking the subscription is the *only* thing that
        // may downgrade, and gates must see it without re-subscribing.
        val store = FakeAuthDataSource(user(subscribed = true))
        val useCase = proStatus(store)

        val emissions = mutableListOf<ProStatus>()
        emissions += useCase().first()
        store.emit(user(subscribed = false))
        emissions += useCase().first()

        assertEquals(listOf(ProStatus.PRO, ProStatus.FREE), emissions)
    }

    @Test
    fun deDuplicatesUnchangedVerdicts() = runBlocking {
        // The user row churns for reasons that have nothing to do with
        // entitlement (token rotation, email confirmation); a gate should not
        // re-evaluate for those.
        val store = FakeAuthDataSource(user(subscribed = true, username = "a"))
        val collected = mutableListOf<ProStatus>()
        val job = launch {
            proStatus(store).invoke().take(2).toList(collected)
        }
        yield()
        store.emit(user(subscribed = true, username = "b"))
        yield()
        store.emit(user(subscribed = false, username = "b"))
        job.join()

        assertEquals(listOf(ProStatus.PRO, ProStatus.FREE), collected)
    }

    private fun proStatus(store: AuthDataSource) = GetProStatusUseCase(GetUserUseCase(store))
}

/**
 * Records writes as well as answering reads, so a test can assert that a read
 * path stayed a read path.
 */
private class FakeAuthDataSource(initial: User?) : AuthDataSource {
    private val users = MutableStateFlow(initial)

    var updateSubscribedCalls: Int = 0
        private set

    val current: User? get() = users.value

    fun emit(user: User?) {
        users.value = user
    }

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
        users.value = User(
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
        users.value = null
    }

    override suspend fun clearLocalUserData() = Unit

    override fun getUser(): Flow<User?> = users

    override suspend fun updateEmailConfirmed(confirmed: Boolean) {
        users.value = users.value?.copy(emailConfirmed = confirmed)
    }

    override suspend fun updateSubscribed(subscribed: Boolean) {
        updateSubscribedCalls++
        users.value = users.value?.copy(subscribed = subscribed)
    }

    override suspend fun getUserOnce(): User? = users.value
}
