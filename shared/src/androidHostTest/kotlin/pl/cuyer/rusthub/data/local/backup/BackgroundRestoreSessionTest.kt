package pl.cuyer.rusthub.data.local.backup

import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.CancellationException
import org.junit.Before
import org.junit.After
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import pl.cuyer.rusthub.UserPreferencesProto
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCase
import kotlin.test.*

class BackgroundRestoreSessionTest {
    @Before fun initializeCrashReporter() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }
    @After fun clearCrashReporter() { unmockkStatic(FirebaseCrashlytics::class) }

    @Test
    fun signInCompletesBeforeTheNewInstallationAndTopicsAreRegistered() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.Created, user)
        fixture.run()
        assertEquals(listOf("restore", "fid", "register", "force_wipe_24h:false", "force_wipe_1h:false", "force_wipe_24h_v2:true",
            "force_wipe_1h_v2:true"), fixture.events)
        assertFalse(fixture.cleared)
    }

    @Test
    fun noKeyKeepsOnboardingAvailableWhileRestoringTopicPreference() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.Created, null)
        fixture.run(enabled = false)
        assertEquals(listOf("restore", "force_wipe_24h:false", "force_wipe_1h:false",
            "force_wipe_24h_v2:false", "force_wipe_1h_v2:false"),
            fixture.events)
        assertFalse(fixture.cleared)
    }

    @Test
    fun revokedSessionClearsTheTypedKeyAndSessionBeforeFurtherBackgroundWork() =
        runBlocking<Unit> {
            val fixture = Fixture(HttpStatusCode.Unauthorized, user)
            fixture.run()
            assertTrue(fixture.cleared)
            assertEquals(listOf("restore", "fid", "register", "clear", "force_wipe_24h:false", "force_wipe_1h:false", "force_wipe_24h_v2:true",
                "force_wipe_1h_v2:true"), fixture.events)
        }

    @Test
    fun transientNotificationFailurePreservesTheSessionForStartupRetry() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.ServiceUnavailable, user)
        fixture.run()
        assertFalse(fixture.cleared)
        coVerify(exactly = 1) { fixture.restore.restoreSession() }
    }

    @Test
    fun raidRestorationPrecedesFidRegistrationAndHasNoActivityDependency() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.Created, user)
        fixture.run(restoreReminders = { fixture.events += "raids" })
        assertEquals(listOf("restore", "raids", "fid", "register", "force_wipe_24h:false", "force_wipe_1h:false", "force_wipe_24h_v2:true",
            "force_wipe_1h_v2:true"), fixture.events)
    }

    @Test
    fun failedRaidRefreshDoesNotPreventPushRegistration() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.Created, user)
        fixture.run(restoreReminders = { throw java.io.IOException("Offline") })
        assertTrue("register" in fixture.events)
        assertTrue("force_wipe_1h_v2:true" in fixture.events)
        assertFalse("force_wipe_1h:true" in fixture.events)
        assertFalse(fixture.cleared)
    }

    @Test
    fun canceledBackupDoesNotContinueDetachedRegistrationWork() = runBlocking<Unit> {
        val fixture = Fixture(HttpStatusCode.Created, user)
        assertFailsWith<CancellationException> {
            fixture.run(restoreReminders = { throw CancellationException("Backup expired") })
        }
        assertEquals(listOf("restore"), fixture.events)
    }

    private class Fixture(status: HttpStatusCode, restoredUser: User?) {
        val events = mutableListOf<String>()
        var cleared = false
        val restore = mockk<RestoreCredentialsUseCase>().also {
            coEvery { it.restoreSession() } coAnswers { events += "restore"; restoredUser != null }
        }
        val session = mockk<AuthSessionDataSource>().also {
            coEvery { it.getUserOnce() } returns restoredUser
        }
        val client = HttpClient(MockEngine {
            events += "register"
            respond("", status)
        }) {
            install(ContentNegotiation) { json(Json) }
            defaultRequest {
                url("https://test.invalid/")
                contentType(ContentType.Application.Json)
            }
        }
        val installation = object : RestoredMessagingInstallation {
            override suspend fun installationId(): String {
                events += "fid"
                return "new-fid"
            }
            override suspend fun setTopic(topic: String, enabled: Boolean) {
                events += "$topic:$enabled"
            }
        }

        suspend fun run(enabled: Boolean = true, restoreReminders: suspend () -> Unit = {}) {
            try {
                restoreBackgroundSession(restore, session,
                    RestoredNotificationRegistration(client, installation),
                    UserPreferencesProto(forceWipeReminders = enabled),
                    clearRevokedSession = { cleared = true; events += "clear" },
                    restoreReminders = restoreReminders,
                )
            } finally { client.close() }
        }
    }

    private val user = User("test@example.invalid", "test", "fresh-jwt", "refresh", "account",
        AuthProvider.LOCAL, subscribed = true, emailConfirmed = true)
}
