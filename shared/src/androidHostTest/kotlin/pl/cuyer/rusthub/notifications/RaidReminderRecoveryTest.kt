@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.cuyer.rusthub.notifications

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.*
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.local.raid.RaidDataSourceImpl
import pl.cuyer.rusthub.data.network.raid.RaidClientImpl
import pl.cuyer.rusthub.data.network.raid.mapper.toDto
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkResult
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.usecase.*
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.CrashReporter
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.test.*

/** Real Room, HTTP serialization and Android alarms exercise the complete recovery pipeline. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class RaidReminderRecoveryTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()
    private val manager get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val alarms get() = shadowOf(manager).scheduledAlarms
    private val codec = Json { encodeDefaults = true }
    private val future = Clock.System.now() + 2.hours
    private val raid get() = Raid("one", "Current name", future.toLocalDateTime(
        TimeZone.currentSystemDefault()), persistentListOf(), null, true)
    private var user: User? = User("mail", "account", "jwt", "refresh", "id",
        AuthProvider.LOCAL, subscribed = true, emailConfirmed = true)
    private val auth = mockk<AuthSessionDataSource>().also {
        coEvery { it.getUserOnce() } answers { user }
    }
    private val crashlytics = mockk<FirebaseCrashlytics>(relaxed = true)
    private lateinit var db: RustHubDatabase
    private lateinit var local: RaidDataSourceImpl
    private val scheduler get() = AlarmScheduler(context)
    private val reconcile get() = ReconcileRaidRemindersUseCase(local, auth, scheduler)
    private val clients = mutableListOf<HttpClient>()

    @Before fun start() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns crashlytics
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        db = Room.databaseBuilder<RustHubDatabase>(context,
            context.getDatabasePath("reminder-${UUID.randomUUID()}.db").absolutePath)
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        local = RaidDataSourceImpl(db)
    }

    @After fun stop() {
        clients.forEach { it.close() }
        db.close()
        unmockkStatic(FirebaseCrashlytics::class)
    }

    private fun work(remote: List<Raid> = listOf(raid),
        status: HttpStatusCode = HttpStatusCode.OK): RaidReminderWork {
        val client = HttpClient(MockEngine {
            assertEquals("/raids", it.url.encodedPath)
            respond(codec.encodeToString(remote.map { raid -> raid.toDto() }), status,
                headersOf("Content-Type", ContentType.Application.Json.toString()))
        }) {
            install(ContentNegotiation) { json(codec) }
            defaultRequest { url("https://test.invalid/") }
        }.also(clients::add)
        return RaidReminderWork(auth, GetRaidsUseCase(
            RaidClientImpl(client, codec, local), local, reconcile), reconcile)
    }

    @Test fun offlineBootRecoveryRearmsOnlyPersistedEnabledFutureReminders() = runBlocking {
        local.replaceRaids(listOf(raid, raid.copy(id = "disabled", raidStartReminderEnabled = false),
            raid.copy(id = "expired", dateTime = (Clock.System.now() - 1.hours)
                .toLocalDateTime(TimeZone.currentSystemDefault()))))
        assertEquals(BackgroundWorkResult.SUCCESS, work(status = HttpStatusCode.ServiceUnavailable)
            .restoreLocal())
        assertEquals(future.toEpochMilliseconds(), alarms.single().triggerAtTime)
    }

    @Test fun restoreWithEmptyDatabaseRefetchesAndArmsTheServerReminder() = runBlocking {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())
        assertEquals(raid.copy(dateTime = local.observeRaids().first().single().dateTime),
            local.observeRaids().first().single())
        assertEquals(ShadowAlarmManager.WINDOW_HEURISTIC, alarms.single().windowLengthMs)
    }

    @Test fun failedNetworkSyncKeepsCachedRemindersArmedAndRetries() = runBlocking {
        local.upsertRaid(raid)
        assertEquals(BackgroundWorkResult.RETRY, work(status = HttpStatusCode.ServiceUnavailable)
            .run())
        assertEquals(listOf(raid), local.observeRaids().first())
        assertEquals(1, alarms.size)
    }

    @Test fun remoteDisableOverridesOldLocalFlagsAndCancelsTheAlarm() = runBlocking {
        local.upsertRaid(raid)
        reconcile()
        val disabled = raid.copy(raidStartReminderEnabled = false,
            presenceOfflineToOnlineEnabled = true)
        assertEquals(BackgroundWorkResult.SUCCESS, work(listOf(disabled)).run())
        assertEquals(listOf(disabled), local.observeRaids().first())
        assertTrue(alarms.isEmpty())
    }

    @Test fun deletionOnAnotherDeviceRemovesCacheAndPendingAlarm() = runBlocking {
        local.upsertRaid(raid)
        reconcile()
        assertEquals(BackgroundWorkResult.SUCCESS, work(emptyList()).run())
        assertTrue(local.observeRaids().first().isEmpty())
        assertTrue(alarms.isEmpty())
    }

    @Test fun emptyRemoteSnapshotNeverLeavesGhostRaids() = runBlocking {
        local.replaceRaids(listOf(raid, raid.copy(id = "two")))
        local.replaceRaids(emptyList())
        assertTrue(local.observeRaids().first().isEmpty())
    }

    @Test fun logoutOrExpiredSubscriptionCancelsCachedReminders() = runBlocking {
        local.upsertRaid(raid)
        reconcile()
        user = user!!.copy(subscribed = false)
        reconcile()
        assertTrue(alarms.isEmpty())
        user = user!!.copy(subscribed = true)
        reconcile()
        user = null
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())
        assertTrue(alarms.isEmpty())
    }

    @Test fun timezoneTravelPreservesTheInstantFromDisk() = runBlocking {
        val original = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Warsaw"))
            local.upsertRaid(raid)
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
            reconcile()
            assertEquals(future.toEpochMilliseconds(), alarms.single().triggerAtTime)
        } finally { java.util.TimeZone.setDefault(original) }
    }

    @Test fun editedFutureDisabledDeletedOrSignedOutRaidCannotDeliverStaleBroadcast() =
        runBlocking {
            val due = GetDueRaidReminderUseCase(local, auth)
            val expired = raid.copy(dateTime = (Clock.System.now() - 1.hours)
                .toLocalDateTime(TimeZone.currentSystemDefault()))
            local.upsertRaid(expired)
            assertEquals(expired, due(raid.id))
            local.upsertRaid(raid)
            assertNull(due(raid.id))
            local.upsertRaid(expired.copy(raidStartReminderEnabled = false))
            assertNull(due(raid.id))
            local.upsertRaid(expired)
            user = null
            assertNull(due(raid.id))
            user = User("mail", "account", "jwt", "refresh", "id", AuthProvider.LOCAL,
                subscribed = true, emailConfirmed = true)
            local.deleteRaid(raid.id)
            assertNull(due(raid.id))
        }

    @Test fun cancellationPropagatesWithoutBecomingAnEndlessRetry() = runBlocking {
        val interrupted = mockk<ReconcileRaidRemindersUseCase>()
        coEvery { interrupted.invoke(any()) } throws CancellationException("stopped")
        val work = RaidReminderWork(auth, mockk(), interrupted)
        assertFailsWith<CancellationException> { work.restoreLocal() }
        verify(exactly = 0) { crashlytics.recordException(any()) }
    }
}
