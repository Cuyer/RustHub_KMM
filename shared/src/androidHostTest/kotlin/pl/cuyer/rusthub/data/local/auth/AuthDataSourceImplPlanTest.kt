package pl.cuyer.rusthub.data.local.auth

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.google.firebase.crashlytics.FirebaseCrashlytics
import database.ElectricityPlanEntity
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.data.local.electricity.ElectricityPlanSyncStoreImpl
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanSyncScheduler
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// Robolectric with Crashlytics stubbed, like AuthRestoreLifecycleTest: every teardown step logs
// through AuthLogoutLogger, which writes to CrashReporter. Plans and the account share one
// real database, as in the app.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class AuthDataSourceImplPlanTest {
    private lateinit var db: RustHubDatabase
    private lateinit var store: ElectricityPlanSyncStoreImpl
    private lateinit var auth: AuthDataSourceImpl
    private val scheduler = FakePlanSyncScheduler()

    private val secure = object : SecureTokenStorage {
        var tokens: SecureTokens? = null
        override suspend fun save(tokens: SecureTokens) {
            this.tokens = tokens
        }
        override suspend fun load() = tokens
        override suspend fun clear() {
            tokens = null
        }
    }

    @BeforeTest
    fun setUp() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        store = ElectricityPlanSyncStoreImpl(
            db = db,
            guard = ElectricityPlanEditGuard(),
            conflictName = { "$it (conflict)" },
            onConflict = {},
            onInvalid = { _, _ -> },
        )
        val raids = mockk<RaidDataSource>(relaxed = true)
        every { raids.observeRaids() } returns flowOf(emptyList())
        auth = AuthDataSourceImpl(db, mockk(relaxed = true), secure,
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true), raids,
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true),
            mockk(relaxed = true), planSyncStore = store, planSyncScheduler = scheduler)
    }

    @AfterTest
    fun tearDown() {
        db.close()
        unmockkStatic(FirebaseCrashlytics::class)
    }

    private suspend fun signIn(provider: AuthProvider, account: String = "account") =
        auth.insertUser(
        email = null, username = account, accessToken = "access", refreshToken = "refresh",
        obfuscatedId = account, provider = provider, subscribed = false,
        emailConfirmed = true, accountDurability = AccountDurability.Unknown,
        anonymousExpiresAt = null,
    )

    private suspend fun seed(id: String, state: PlanSyncState, serverVersion: Long?) {
        db.electricityPlanDao().insert(
            ElectricityPlanEntity(
                id = id,
                name = id,
                updated_at = 100,
                element_count = 0,
                imported = false,
                payload = """{"id":"$id"}""",
                server_version = serverVersion,
                sync_state = state.name,
                unacked_hashes = null,
            ),
        )
    }

    private suspend fun seedSyncedAndUnsynced(owner: String = "account") {
        store.adoptAccount(owner)
        seed("synced", PlanSyncState.SYNCED, serverVersion = 3)
        seed("edited", PlanSyncState.PENDING, serverVersion = 4)
        seed("new", PlanSyncState.PENDING, serverVersion = null)
        store.finishPage(cursor = 9, hasMore = false, livePlans = 2, limit = 100, nowMs = 50)
    }

    private suspend fun row(id: String) = db.electricityPlanDao().get(id)

    @Test
    fun `signing out of a full account keeps unsynced plans and resets the cursor`() =
        runBlocking {
            signIn(AuthProvider.GOOGLE)
            seedSyncedAndUnsynced()

            auth.deleteUser()

            assertNull(row("synced"))
            assertNotNull(row("edited"))
            assertNotNull(row("new"))
            assertEquals(0, store.checkpoint().cursor)
            assertEquals(0, store.checkpoint().lastPullAtMs)
            assertEquals(1, scheduler.cancelled)
        }

    @Test
    fun `a guest signing out keeps every plan`() = runBlocking {
        signIn(AuthProvider.ANONYMOUS)
        seedSyncedAndUnsynced()

        auth.deleteUser()

        assertNotNull(row("synced"))
        assertNotNull(row("edited"))
        assertNotNull(row("new"))
        assertEquals(1, scheduler.cancelled)
    }

    @Test
    fun `a full account that never synced leaves a guest's plans alone on sign-out`() =
        runBlocking {
            signIn(AuthProvider.ANONYMOUS, account = "guest")
            seedSyncedAndUnsynced(owner = "guest")
            auth.clearLocalUserData()
            signIn(AuthProvider.GOOGLE, account = "full")

            auth.deleteUser()

            assertNotNull(row("synced"))
            assertNotNull(row("edited"))
            assertNotNull(row("new"))
        }

    @Test
    fun `switching away from a guest leaves plans for the next account`() = runBlocking {
        signIn(AuthProvider.ANONYMOUS)
        seedSyncedAndUnsynced()

        auth.clearLocalUserData()

        assertNotNull(row("synced"))
        assertNotNull(row("edited"))
        assertNotNull(row("new"))
        assertEquals(9, store.checkpoint().cursor)
    }
}
