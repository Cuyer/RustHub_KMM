package pl.cuyer.rusthub.data.local.auth

import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.search.ConsoleSearchQueryDataSource
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

// Robolectric with Crashlytics stubbed, like AuthRestoreLifecycleTest: every teardown step logs
// through AuthLogoutLogger, which writes to CrashReporter.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AuthDataSourceImplConsoleTeardownTest {
    @BeforeTest
    fun disableTelemetry() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @AfterTest
    fun restoreTelemetryFactory() = unmockkStatic(FirebaseCrashlytics::class)

    private val consoleCache = mockk<ConsoleServerCacheDataSource>(relaxed = true)
    private val consoleSearch = mockk<ConsoleSearchQueryDataSource>(relaxed = true)
    private val raids = mockk<RaidDataSource>(relaxed = true) {
        // The teardown reads the raids to cancel their alarms; a relaxed Flow would be empty.
        every { observeRaids() } returns flowOf(emptyList())
    }

    private val db = mockk<RustHubDatabase>(relaxed = true) {
        // The teardown logs who was signed in; nobody is, here.
        every { authDao() } returns mockk(relaxed = true) { coEvery { getUser() } returns null }
    }

    @Test
    fun clearLocalUserDataClearsConsoleCacheAndConsoleSearchHistory() = runBlocking {
        val auth = AuthDataSourceImpl(
            db = db,
            tokenRefresher = mockk(relaxed = true),
            secureTokenStorage = mockk(relaxed = true),
            serverDataSource = mockk(relaxed = true),
            filtersDataSource = mockk(relaxed = true),
            filtersOptionsDataSource = mockk(relaxed = true),
            searchQueryDataSource = mockk(relaxed = true),
            itemSearchQueryDataSource = mockk(relaxed = true),
            monumentSearchQueryDataSource = mockk(relaxed = true),
            favouriteSyncDataSource = mockk(relaxed = true),
            subscriptionSyncDataSource = mockk(relaxed = true),
            raidDataSource = raids,
            steamUserDataSource = mockk(relaxed = true),
            steamPresenceDataSource = mockk(relaxed = true),
            alarmScheduler = mockk(relaxed = true),
            userSyncScheduler = mockk(relaxed = true),
            restoreCredentialStore = mockk(relaxed = true),
            consoleServerCacheDataSource = consoleCache,
            consoleSearchQueryDataSource = consoleSearch,
            planSyncStore = mockk(relaxed = true),
            planSyncScheduler = mockk(relaxed = true),
        )

        auth.clearLocalUserData()

        coVerify(exactly = 1) { consoleCache.clearAll() }
        coVerify(exactly = 1) { consoleSearch.clearQueries() }
    }
}
