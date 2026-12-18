package pl.cuyer.rusthub.data.sync.background

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.data.local.electricity.ElectricityPlanDataSourceImpl
import pl.cuyer.rusthub.data.local.electricity.ElectricityPlanSyncStoreImpl
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanCodec
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushStatus
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncPage
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan
import pl.cuyer.rusthub.domain.model.electricity.sync.canonicalPlanJson
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityPlanSyncRepository
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

// Robolectric for the real Room store, as in ElectricityPlanSyncStoreImplTest.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityPlanSyncWorkTest {
    private lateinit var db: RustHubDatabase
    private lateinit var store: ElectricityPlanSyncStoreImpl
    private lateinit var plans: ElectricityPlanDataSourceImpl
    private val auth = FakeAuth(user("me"))
    private val server = FakeServer()
    private val repository = ScriptedRepository(server)
    private var copies = 0
    private var conflicts = 0
    private val rejected = mutableListOf<Int>()

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        store = ElectricityPlanSyncStoreImpl(
            db = db,
            guard = ElectricityPlanEditGuard(),
            newId = { "copy${++copies}" },
            conflictName = { "$it (conflict)" },
            onConflict = { conflicts++ },
            onInvalid = { _, _ -> },
        )
        plans = ElectricityPlanDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun work(maxRequests: Int = 40) = ElectricityPlanSyncWork(
        authDataSource = auth,
        repository = repository,
        store = store,
        clock = FixedClock(9_000),
        paceMs = 1_000,
        maxRequests = maxRequests,
        onRejected = { rejected += it },
    )

    private fun plan(id: String, elements: Int = 0) = ElectricityPlan(
        id = id,
        name = "Plan $id",
        createdAtMs = 1,
        updatedAtMs = 100,
        elements = List(elements) { PlacedElement("e$it", "electric.andswitch", 0f, 0f) },
    )

    private fun json(plan: ElectricityPlan) = canonicalPlanJson(ElectricityPlanCodec.encode(plan))!!

    private suspend fun row(id: String) = db.electricityPlanDao().get(id)

    private suspend fun state(id: String) = row(id)?.sync_state

    @Test
    fun doesNothingWithoutASignedInAccount() = runTest {
        plans.insert(plan("a"), imported = false)

        auth.current = null
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())
        auth.current = user(null)
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(0, repository.calls.size)
        assertEquals(PlanSyncState.PENDING.name, state("a"))
    }

    @Test
    fun uploadsPlansAlreadyOnThePhoneAfterTheUpdate() = runTest {
        plans.insert(plan("a"), imported = false)
        plans.insert(plan("b", elements = 2), imported = false)

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(setOf("a", "b"), server.live().keys)
        assertEquals(json(plan("b", elements = 2)), server.live().getValue("b"))
        for (id in listOf("a", "b")) {
            assertEquals(PlanSyncState.SYNCED.name, state(id), id)
            assertEquals(server.versionOf(id), row(id)?.server_version, id)
        }
        val checkpoint = store.checkpoint()
        assertEquals("me", checkpoint.ownerId)
        assertEquals(false, checkpoint.lastAttemptFailed)
    }

    @Test
    fun pullsEveryPageUntilHasMoreIsFalseAndSavesTheCursor() = runTest {
        server.pageSize = 2
        for (id in listOf("s1", "s2", "s3", "s4", "s5")) server.put(id, json(plan(id)))

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(3, repository.calls.size)
        assertEquals(listOf(0L, 2L, 4L), repository.calls.map { it.cursor })
        for (id in listOf("s1", "s2", "s3", "s4", "s5")) {
            assertEquals(PlanSyncState.SYNCED.name, state(id), id)
        }
        assertEquals(5L, store.checkpoint().cursor)
        assertEquals(9_000L, store.checkpoint().lastPullAtMs)
    }

    @Test
    fun aBusyOrThrottledServerMeansRetryLater() = runTest {
        plans.insert(plan("a"), imported = false)
        repository.script.add { _, _ -> PlanSyncOutcome.RetryLater }

        assertEquals(BackgroundWorkResult.RETRY, work().run())

        assertEquals(PlanSyncState.PENDING.name, state("a"))
        assertTrue(store.checkpoint().lastAttemptFailed)
        assertTrue(work().hasPendingWork())
    }

    @Test
    fun aSignedOutAnswerEndsTheRunQuietly() = runTest {
        plans.insert(plan("a"), imported = false)
        repository.script.add { _, _ -> PlanSyncOutcome.SignedOut }

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(1, repository.calls.size)
        assertEquals(PlanSyncState.PENDING.name, state("a"))
    }

    @Test
    fun aRejectedBatchMarksItsPlansInvalidAndGoesOn() = runTest {
        plans.insert(plan("a"), imported = false)
        repository.script.add { _, _ -> PlanSyncOutcome.Rejected }

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(PlanSyncState.INVALID.name, state("a"))
        assertEquals(listOf(1), rejected)
        assertEquals(2, repository.calls.size)
        assertTrue(repository.calls[1].push.isEmpty())
    }

    @Test
    fun aRejectedBatchOfDeletesOnlyIsRetried() = runTest {
        plans.insert(plan("a"), imported = false)
        work().run()
        plans.delete("a")
        repository.script.add { _, _ -> PlanSyncOutcome.Rejected }

        assertEquals(BackgroundWorkResult.RETRY, work().run())

        assertEquals("a", db.electricityPlanDao().getPendingDelete("a")?.id)
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun aLostResponseDoesNotMakeAConflictCopy() = runTest {
        plans.insert(plan("a"), imported = false)
        // The server stores the push, then the answer never arrives.
        repository.script.add { cursor, push ->
            server.sync(cursor, push)
            PlanSyncOutcome.RetryLater
        }
        assertEquals(BackgroundWorkResult.RETRY, work().run())
        plans.update(plan("a", elements = 3))

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(PlanSyncState.SYNCED.name, state("a"))
        assertNull(row("copy1"))
        assertEquals(0, conflicts)
        assertEquals(json(plan("a", elements = 3)), server.live().getValue("a"))
        assertEquals(server.versionOf("a"), row("a")?.server_version)
    }

    @Test
    fun aPlanOverTheLimitWaitsForRoom() = runTest {
        server.limit = 2
        server.put("s1", json(plan("s1")))
        server.put("s2", json(plan("s2")))
        plans.insert(plan("a"), imported = false)

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())
        assertEquals(PlanSyncState.OVER_LIMIT.name, state("a"))
        assertEquals(PlanSyncState.SYNCED.name, state("s2"))

        server.delete("s2")
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(PlanSyncState.SYNCED.name, state("a"))
        assertNull(row("s2"))
        assertEquals(setOf("s1", "a"), server.live().keys)
    }

    @Test
    fun switchingAccountsUploadsKeptPlansIntoTheNewAccount() = runTest {
        plans.insert(plan("a"), imported = false)
        work().run()

        val other = FakeServer()
        repository.server = other
        auth.current = user("you")
        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(setOf("a"), other.live().keys)
        assertEquals(PlanSyncState.SYNCED.name, state("a"))
        assertEquals(other.versionOf("a"), row("a")?.server_version)
        assertEquals("you", store.checkpoint().ownerId)
    }

    @Test
    fun aSignOutDuringARunEndsItAndKeepsTheCursorReset() = runTest {
        plans.insert(plan("a"), imported = false)
        repository.script.add { cursor, push ->
            store.dropSyncedPlans("me")
            server.sync(cursor, push)
        }

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        assertEquals(1, repository.calls.size)
        assertEquals(0, store.checkpoint().cursor)
        assertEquals(PlanSyncState.PENDING.name, state("a"))
    }

    @Test
    fun requestsArePaced() = runTest {
        server.pageSize = 1
        server.put("s1", json(plan("s1")))
        server.put("s2", json(plan("s2")))
        repository.now = { testScheduler.currentTime }

        assertEquals(BackgroundWorkResult.SUCCESS, work().run())

        val times = repository.calls.map { it.atMs }
        assertEquals(2, times.size)
        assertEquals(0L, times[0])
        assertTrue(times[1] >= 1_000, "second request at ${times[1]}")
    }

    @Test
    fun aRunThatNeverSettlesStopsAtItsRequestBudget() = runTest {
        val endless: suspend (Long, List<PlanPushEntry>) -> PlanSyncOutcome = { cursor, _ ->
            PlanSyncOutcome.Page(
                PlanSyncPage(emptyList(), emptyList(), cursor, true, 0, 100),
            )
        }
        repeat(5) { repository.script += endless }

        assertEquals(BackgroundWorkResult.RETRY, work(maxRequests = 3).run())

        assertEquals(3, repository.calls.size)
    }

    private fun user(obfuscatedId: String?) = User(
        email = null,
        username = "anon",
        accessToken = "access",
        refreshToken = "refresh",
        obfuscatedId = obfuscatedId,
        provider = AuthProvider.ANONYMOUS,
        subscribed = false,
        emailConfirmed = true,
    )

    private class Call(val cursor: Long, val push: List<PlanPushEntry>, val atMs: Long)

    /** Answers from [script] first, then from [server]; records every call. */
    private class ScriptedRepository(var server: FakeServer) : ElectricityPlanSyncRepository {
        val script = ArrayDeque<suspend (Long, List<PlanPushEntry>) -> PlanSyncOutcome>()
        val calls = mutableListOf<Call>()
        var now: () -> Long = { 0 }

        override suspend fun sync(cursor: Long, push: List<PlanPushEntry>): PlanSyncOutcome {
            calls += Call(cursor, push, now())
            val scripted = script.removeFirstOrNull()
            return scripted?.invoke(cursor, push) ?: server.sync(cursor, push)
        }
    }

    /** The backend's rules in miniature: versions from one counter, tombstones kept. */
    private class FakeServer {
        private class Stored(val version: Long, val payload: String?)

        private val plans = LinkedHashMap<String, Stored>()
        private var counter = 0L
        var pageSize = 100
        var limit = 100

        fun live(): Map<String, String> =
            plans.filterValues { it.payload != null }.mapValues { it.value.payload!! }

        fun versionOf(id: String): Long? = plans[id]?.version

        fun put(id: String, payload: String) {
            plans[id] = Stored(++counter, payload)
        }

        fun delete(id: String) {
            plans[id] = Stored(++counter, null)
        }

        private fun change(id: String) = plans.getValue(id).let {
            RemotePlan(id, it.version, it.payload == null, it.payload)
        }

        fun sync(cursor: Long, push: List<PlanPushEntry>): PlanSyncOutcome {
            val written = mutableSetOf<Long>()
            val results = push.map { entry ->
                val stored = plans[entry.id]
                val current = stored?.version
                when {
                    entry.deleted && stored == null ->
                        PlanPushOutcome(entry.id, PlanPushStatus.APPLIED, counter, null)
                    entry.deleted && current == entry.baseVersion -> {
                        delete(entry.id)
                        written += counter
                        PlanPushOutcome(entry.id, PlanPushStatus.APPLIED, counter, null)
                    }
                    stored != null && stored.payload == entry.payload ->
                        PlanPushOutcome(entry.id, PlanPushStatus.APPLIED, current, null)
                    stored != null && current != entry.baseVersion ->
                        PlanPushOutcome(entry.id, PlanPushStatus.CONFLICT, null, change(entry.id))
                    (stored?.payload == null) && live().size >= limit ->
                        PlanPushOutcome(entry.id, PlanPushStatus.LIMIT, null, null)
                    else -> {
                        put(entry.id, entry.payload!!)
                        written += counter
                        PlanPushOutcome(entry.id, PlanPushStatus.APPLIED, counter, null)
                    }
                }
            }
            val above = plans.keys.map(::change)
                .filter { it.version > cursor && it.version !in written }
                .sortedBy { it.version }
            val page = above.take(pageSize)
            val hasMore = above.size > page.size
            return PlanSyncOutcome.Page(
                PlanSyncPage(
                    results = results,
                    changes = page,
                    cursor = if (hasMore) page.last().version else counter,
                    hasMore = hasMore,
                    livePlans = live().size,
                    limit = limit,
                ),
            )
        }
    }

    private class FakeAuth(initial: User?) : AuthDataSource {
        var current: User? = initial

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
        ) = Unit

        override suspend fun deleteUser() {
            current = null
        }

        override suspend fun clearLocalUserData() = Unit

        override fun getUser(): Flow<User?> = flowOf(current)

        override suspend fun updateEmailConfirmed(confirmed: Boolean) = Unit

        override suspend fun updateSubscribed(subscribed: Boolean) = Unit

        override suspend fun getUserOnce(): User? = current
    }
}
