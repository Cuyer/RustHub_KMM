package pl.cuyer.rusthub.domain.usecase

import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

// Robolectric with Crashlytics stubbed: the sign-out path logs through AuthLogoutLogger, which
// writes to CrashReporter, so these rules cannot run as plain common tests.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AccountPlanRulesTest {
    private val repository = mockk<AuthRepository>()
    private val dataSource = mockk<AuthDataSource>(relaxed = true)

    @BeforeTest
    fun disableTelemetry() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @AfterTest
    fun restoreTelemetryFactory() = unmockkStatic(FirebaseCrashlytics::class)

    @Test
    fun `logout syncs plans before signing out`() = runTest {
        val events = mutableListOf<String>()
        every { repository.logout() } returns flow {
            events += "logout"
            emit(Result.Success(Unit))
        }
        val logout = LogoutUserUseCase(repository, dataSource) { events += "sync" }

        assertIs<Result.Success<Unit>>(logout().first())

        assertEquals(listOf("sync", "logout"), events)
    }

    @Test
    fun `logout goes on when the plan sync fails or hangs`() = runTest {
        every { repository.logout() } returns flowOf(Result.Success(Unit))

        val failing = LogoutUserUseCase(repository, dataSource) { error("offline") }
        assertIs<Result.Success<Unit>>(failing().first())

        val hanging = LogoutUserUseCase(repository, dataSource) { awaitCancellation() }
        val started = currentTime
        assertIs<Result.Success<Unit>>(hanging().first())
        assertEquals(10_000L, currentTime - started)
    }

    @Test
    fun `deleting the account clears every plan`() = runTest {
        every { repository.deleteAccount("password") } returns flowOf(Result.Success(Unit))
        var cleared = 0
        val delete = DeleteAccountUseCase(repository, dataSource) { cleared++ }

        assertIs<Result.Success<Unit>>(delete("password").first())

        assertEquals(1, cleared)
    }

    @Test
    fun `a failed account deletion keeps the plans`() = runTest {
        every { repository.deleteAccount("password") } returns
            flowOf(Result.Error(IllegalStateException("wrong password")))
        var cleared = 0
        val delete = DeleteAccountUseCase(repository, dataSource) { cleared++ }

        assertIs<Result.Error>(delete("password").first())

        assertEquals(0, cleared)
    }
}
