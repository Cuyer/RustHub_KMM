package pl.cuyer.rusthub.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AccessToken
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Push registration can take Firebase seconds, and the list does not need it. */
class SignInWithoutPushTest {
    private val repository = mockk<AuthRepository>()
    private val dataSource = mockk<AuthDataSource>(relaxUnitFun = true)
    private val push = mockk<MessagingRegistrationManager>()
    private val tokenRefresher = mockk<TokenRefresher>(relaxed = true)
    private val enterAsGuest =
        AuthAnonymouslyUseCase(repository, dataSource, push, tokenRefresher)

    @BeforeTest
    fun setUp() {
        every { repository.authAnonymously() } returns flowOf(
            Result.Success(
                AccessToken(
                    accessToken = "jwt",
                    username = "guest",
                    provider = AuthProvider.ANONYMOUS,
                    subscribed = false,
                    obfuscatedId = "one",
                    refreshToken = "refresh",
                    created = true,
                )
            )
        )
        coEvery { push.currentInstallationId() } coAnswers { awaitCancellation() }
    }

    @Test
    fun entryDoesNotWaitForPushRegistration() = runTest {
        val result = enterAsGuest().first()

        assertEquals(Result.Success(AuthOutcome(created = true)), result)
        coVerify(timeout = 1_000) { push.currentInstallationId() }
    }

    @Test
    fun aCancelWhileTheAccountIsBeingStoredDoesNotCutItShort() = runTest {
        val storing = CompletableDeferred<Unit>()
        val stored = CompletableDeferred<Unit>()
        coEvery {
            dataSource.insertUser(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
            )
        } coAnswers {
            storing.complete(Unit)
            stored.await()
        }
        val entry = launch { enterAsGuest().collect {} }
        storing.await()

        entry.cancel()
        stored.complete(Unit)
        entry.join()

        verify { tokenRefresher.clear() }
        coVerify(timeout = 1_000) { push.currentInstallationId() }
    }
}
