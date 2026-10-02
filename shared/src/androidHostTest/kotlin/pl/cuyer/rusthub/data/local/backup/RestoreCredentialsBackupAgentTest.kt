package pl.cuyer.rusthub.data.local.backup

import android.app.Application
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.UserPreferencesProto
import java.io.File
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class RestoreCredentialsBackupAgentTest {
    @Test
    fun callbackWaitsForSignInAndNotificationRegistrationWithoutAnActivity() {
        val app = RuntimeEnvironment.getApplication()
        assertEquals(Application::class.java, app.javaClass)
        var finished = false
        TestAgent(app) {
            delay(10)
            finished = true
        }.onRestoreFinished()
        assertTrue(finished)
    }

    @Test
    fun callbackBoundsHangingProviderAndReturnsForTheLauncherToRetry() {
        val app = RuntimeEnvironment.getApplication()
        var cancelled = false
        val agent = TestAgent(app) {
            try { awaitCancellation() } finally { cancelled = true }
        }
        agent.budget = 30
        agent.onRestoreFinished()
        assertTrue(cancelled)
    }

    @Test
    fun corruptSettingsDoNotPreventSilentCredentialRestoration() {
        val app = RuntimeEnvironment.getApplication()
        val snapshot = File(app.filesDir, PortablePreferencesBackup.SNAPSHOT_PATH)
        snapshot.parentFile!!.mkdirs()
        snapshot.writeBytes(byteArrayOf(0))
        var attempted = false
        TestAgent(app) {
            assertEquals(UserPreferencesProto(), it)
            attempted = true
        }.onRestoreFinished()
        assertTrue(attempted)
        assertFalse(snapshot.exists())
    }

    @Test
    fun networkFailureReturnsWithoutAUserFacingFailure() {
        val app = RuntimeEnvironment.getApplication()
        TestAgent(app) { throw java.io.IOException("offline") }.onRestoreFinished()
    }

    private class TestAgent(
        app: Application,
        val restore: suspend (UserPreferencesProto) -> Unit,
    ) : RestoreCredentialsBackupAgent() {
        init { attachBaseContext(app) }
        var budget = 20_000L
        override val restoreBudgetMillis get() = budget
        override suspend fun restoreSession(preferences: UserPreferencesProto) = restore(preferences)
    }
}
