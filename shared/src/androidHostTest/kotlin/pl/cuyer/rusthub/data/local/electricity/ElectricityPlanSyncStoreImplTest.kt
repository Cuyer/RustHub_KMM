package pl.cuyer.rusthub.data.local.electricity

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import database.ElectricityPlanDeleteEntity
import database.ElectricityPlanEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanCodec
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.INVALID
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.OVER_LIMIT
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.PENDING
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.SYNCED
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushStatus
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan
import pl.cuyer.rusthub.domain.model.electricity.sync.canonicalPlanJson
import pl.cuyer.rusthub.domain.model.electricity.sync.planHash
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Robolectric because a swallowed error reaches CrashReporter, which throws here (see
// ElectricityPlanDataSourceImplTest), so a broken query fails the test.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityPlanSyncStoreImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var store: ElectricityPlanSyncStoreImpl
    private lateinit var plans: ElectricityPlanDataSourceImpl
    private val guard = ElectricityPlanEditGuard()
    private var copies = 0
    private var conflicts = 0
    private val invalid = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        store = ElectricityPlanSyncStoreImpl(
            db = db,
            guard = guard,
            newId = { "copy${++copies}" },
            conflictName = { "$it (conflict)" },
            onConflict = { conflicts++ },
            onInvalid = { id, _ -> invalid += id },
        )
        plans = ElectricityPlanDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun plan(id: String, name: String = id, updatedAtMs: Long = 100, elements: Int = 0) =
        ElectricityPlan(
            id = id,
            name = name,
            createdAtMs = 1,
            updatedAtMs = updatedAtMs,
            elements = List(elements) { PlacedElement("e$it", "electric.andswitch", 0f, 0f) },
        )

    private fun json(plan: ElectricityPlan) = canonicalPlanJson(ElectricityPlanCodec.encode(plan))!!

    private fun hash(plan: ElectricityPlan) = planHash(json(plan))

    private suspend fun seed(
        plan: ElectricityPlan,
        state: PlanSyncState,
        serverVersion: Long?,
        unacked: String? = null,
        imported: Boolean = false,
    ) {
        db.electricityPlanDao().insert(
            ElectricityPlanEntity(
                id = plan.id,
                name = plan.name,
                updated_at = plan.updatedAtMs,
                element_count = plan.elements.size.toLong(),
                imported = imported,
                payload = ElectricityPlanCodec.encode(plan),
                server_version = serverVersion,
                sync_state = state.name,
                unacked_hashes = unacked,
            ),
        )
    }

    private suspend fun row(id: String) = db.electricityPlanDao().get(id)

    private suspend fun pendingDelete(id: String) = db.electricityPlanDao().getPendingDelete(id)

    private suspend fun decoded(id: String) =
        (plans.getPlan(id) as? PlanDecodeResult.Decoded)?.plan

    private fun live(plan: ElectricityPlan, version: Long) =
        RemotePlan(plan.id, version, deleted = false, payload = json(plan))

    private fun tombstone(id: String, version: Long) = RemotePlan(id, version, true, null)

    @Test
    fun adoptingANewAccountUploadsKeptPlansIntoIt() = runBlocking {
        store.adoptAccount("old")
        seed(plan("a"), SYNCED, serverVersion = 4, unacked = "h")
        seed(plan("b"), OVER_LIMIT, serverVersion = null)
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("gone", 2, null))
        store.finishPage(cursor = 9, hasMore = false, livePlans = 1, limit = 100, nowMs = 50)

        store.adoptAccount("new")

        for (id in listOf("a", "b")) {
            assertEquals(PENDING.name, row(id)?.sync_state, id)
            assertNull(row(id)?.server_version, id)
            assertNull(row(id)?.unacked_hashes, id)
        }
        assertNull(pendingDelete("gone"))
        assertEquals(PlanSyncCheckpoint(ownerId = "new"), store.checkpoint())
    }

    @Test
    fun adoptingTheSameAccountChangesNothing() = runBlocking {
        store.adoptAccount("me")
        seed(plan("a"), SYNCED, serverVersion = 4)
        store.finishPage(cursor = 9, hasMore = false, livePlans = 1, limit = 100, nowMs = 50)

        store.adoptAccount("me")

        assertEquals(SYNCED.name, row("a")?.sync_state)
        assertEquals(9, store.checkpoint().cursor)
    }

    @Test
    fun aPushBatchTakesDeletesFirstAndRespectsCountAndBytes() = runBlocking {
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("gone", 2, null))
        seed(plan("old", updatedAtMs = 1, elements = 40), PENDING, serverVersion = 3)
        seed(plan("new", updatedAtMs = 2, elements = 40), PENDING, serverVersion = null)
        seed(plan("synced", updatedAtMs = 0), SYNCED, serverVersion = 1)

        val byCount = store.nextPush(maxCount = 2, maxBytes = 1_048_576)
        assertEquals(listOf("gone", "old"), byCount.map { it.entry.id })
        assertTrue(byCount[0].entry.deleted)
        assertEquals(2L, byCount[0].entry.baseVersion)
        assertEquals(3L, byCount[1].entry.baseVersion)

        val oneSize = json(plan("old", updatedAtMs = 1, elements = 40)).length
        val byBytes = store.nextPush(maxCount = 20, maxBytes = oneSize + 10)
        assertEquals(listOf("gone", "old"), byBytes.map { it.entry.id })
    }

    @Test
    fun aPlanOverTheSizeLimitIsMarkedInvalidAndNotPushed() = runBlocking {
        seed(plan("huge", elements = 10_000), PENDING, serverVersion = null)
        seed(plan("small"), PENDING, serverVersion = null)
        assertTrue(json(plan("huge", elements = 10_000)).length > 262_144)

        val batch = store.nextPush(maxCount = 20, maxBytes = 1_048_576)

        assertEquals(listOf("small"), batch.map { it.entry.id })
        assertEquals(INVALID.name, row("huge")?.sync_state)
    }

    @Test
    fun aPushedPlanRecordsItsHashUntilAcknowledged() = runBlocking {
        val p = plan("a")
        seed(p, PENDING, serverVersion = null)

        val batch = store.nextPush(20, 1_048_576)
        assertEquals(json(p), batch.single().entry.payload)
        assertEquals(hash(p), batch.single().hash)
        assertEquals(hash(p), row("a")?.unacked_hashes)

        store.nextPush(20, 1_048_576)
        assertEquals(hash(p), row("a")?.unacked_hashes)
    }

    @Test
    fun anAppliedPushMarksThePlanSynced() = runBlocking {
        val p = plan("a")
        seed(p, PENDING, serverVersion = null)
        val batch = store.nextPush(20, 1_048_576)

        store.applyResults(batch, listOf(PlanPushOutcome("a", PlanPushStatus.APPLIED, 4, null)))

        assertEquals(SYNCED.name, row("a")?.sync_state)
        assertEquals(4L, row("a")?.server_version)
        assertNull(row("a")?.unacked_hashes)
    }

    @Test
    fun anAppliedPushOfAPlanEditedSinceStaysPendingWithTheNewVersion() = runBlocking {
        seed(plan("a"), PENDING, serverVersion = 3)
        val batch = store.nextPush(20, 1_048_576)
        plans.update(plan("a", elements = 2))

        store.applyResults(batch, listOf(PlanPushOutcome("a", PlanPushStatus.APPLIED, 4, null)))

        assertEquals(PENDING.name, row("a")?.sync_state)
        assertEquals(4L, row("a")?.server_version)
    }

    @Test
    fun aConflictKeepsBothVersionsAndReportsItOnce() = runBlocking {
        val mine = plan("a", name = "Base", elements = 1)
        val theirs = plan("a", name = "Base", elements = 5, updatedAtMs = 900)
        seed(mine, PENDING, serverVersion = 3)
        val batch = store.nextPush(20, 1_048_576)

        store.applyResults(
            batch,
            listOf(PlanPushOutcome("a", PlanPushStatus.CONFLICT, null, live(theirs, 7))),
        )

        assertEquals(theirs, decoded("a"))
        assertEquals(SYNCED.name, row("a")?.sync_state)
        assertEquals(7L, row("a")?.server_version)
        assertEquals(mine.copy(id = "copy1", name = "Base (conflict)"), decoded("copy1"))
        assertEquals(PENDING.name, row("copy1")?.sync_state)
        assertNull(row("copy1")?.server_version)
        assertEquals(1, conflicts)
    }

    @Test
    fun aConflictWithNoServerPlanPushesAgainAsNew() = runBlocking {
        seed(plan("a"), PENDING, serverVersion = 3)
        val batch = store.nextPush(20, 1_048_576)

        store.applyResults(batch, listOf(PlanPushOutcome("a", PlanPushStatus.CONFLICT, null, null)))

        assertEquals(PENDING.name, row("a")?.sync_state)
        assertNull(row("a")?.server_version)
        assertNull(row("a")?.unacked_hashes)
        assertNull(store.nextPush(20, 1_048_576).single().entry.baseVersion)
    }

    @Test
    fun aLostResponseIsNotAConflict() = runBlocking {
        val p = plan("a")
        seed(p, PENDING, serverVersion = null)
        val lost = store.nextPush(20, 1_048_576)
        plans.update(plan("a", elements = 2))
        val again = store.nextPush(20, 1_048_576)
        assertEquals(1, lost.size)

        store.applyResults(
            again,
            listOf(PlanPushOutcome("a", PlanPushStatus.CONFLICT, null, live(p, 4))),
        )

        assertEquals(PENDING.name, row("a")?.sync_state)
        assertEquals(4L, row("a")?.server_version)
        assertNull(row("copy1"))
        assertEquals(0, conflicts)
    }

    @Test
    fun aLimitAnswerHoldsThePlanAndAnInvalidOneIsReported() = runBlocking {
        seed(plan("a"), PENDING, serverVersion = null)
        seed(plan("b"), PENDING, serverVersion = null)
        val batch = store.nextPush(20, 1_048_576)

        store.applyResults(
            batch,
            listOf(
                PlanPushOutcome("a", PlanPushStatus.LIMIT, null, null),
                PlanPushOutcome("b", PlanPushStatus.INVALID, null, null),
            ),
        )

        assertEquals(OVER_LIMIT.name, row("a")?.sync_state)
        assertEquals(INVALID.name, row("b")?.sync_state)
        assertEquals(listOf("b"), invalid)
        assertTrue(store.nextPush(20, 1_048_576).isEmpty())
        assertFalse(store.hasPendingWork())
    }

    @Test
    fun anAppliedDeleteDropsThePendingDelete() = runBlocking {
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("gone", 2, null))
        val batch = store.nextPush(20, 1_048_576)

        store.applyResults(batch, listOf(PlanPushOutcome("gone", PlanPushStatus.APPLIED, 3, null)))

        assertNull(pendingDelete("gone"))
        assertFalse(store.hasPendingWork())
    }

    @Test
    fun aDeleteThatLostToAnEditElsewhereBringsTheEditBack() = runBlocking {
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("a", 2, null))
        val batch = store.nextPush(20, 1_048_576)
        val theirs = plan("a", elements = 3)

        store.applyResults(
            batch,
            listOf(PlanPushOutcome("a", PlanPushStatus.CONFLICT, null, live(theirs, 5))),
        )

        assertNull(pendingDelete("a"))
        assertEquals(theirs, decoded("a"))
        assertEquals(SYNCED.name, row("a")?.sync_state)
    }

    @Test
    fun aPulledTombstoneDeletesASyncedPlan() = runBlocking {
        seed(plan("a"), SYNCED, serverVersion = 3)

        store.applyChanges(listOf(tombstone("a", 4)))

        assertNull(row("a"))
    }

    @Test
    fun aPulledChangeReplacesASyncedPlanAndKeepsItsImportedFlag() = runBlocking {
        seed(plan("a"), SYNCED, serverVersion = 3, imported = true)
        val theirs = plan("a", name = "Theirs", elements = 2, updatedAtMs = 700)

        store.applyChanges(listOf(live(theirs, 4)))

        assertEquals(theirs, decoded("a"))
        val stored = row("a")!!
        assertEquals("Theirs", stored.name)
        assertEquals(700L, stored.updated_at)
        assertEquals(2L, stored.element_count)
        assertTrue(stored.imported)
        assertEquals(4L, stored.server_version)
    }

    @Test
    fun anEchoOfThisPhonesPushChangesNothing() = runBlocking {
        val p = plan("a")
        seed(p, PENDING, serverVersion = 5)

        store.applyChanges(listOf(live(plan("a", elements = 9), 5)))

        assertEquals(p, decoded("a"))
        assertEquals(PENDING.name, row("a")?.sync_state)
        assertEquals(0, conflicts)
    }

    @Test
    fun aPlanFromANewerAppIsStoredAsItCame() = runBlocking {
        val newer = """{"id":"n","name":"Future","schemaVersion":99,"elements":[{"z":1}]}"""

        store.applyChanges(listOf(RemotePlan("n", 2, false, newer)))

        assertEquals(newer, row("n")?.payload)
        assertEquals(PlanDecodeResult.NewerSchema(99), plans.getPlan("n"))
        assertEquals("Future", plans.observePlans().first().single().name)
        assertEquals(SYNCED, plans.observePlans().first().single().syncState)
        assertTrue(store.nextPush(20, 1_048_576).isEmpty())
    }

    @Test
    fun roomOnTheAccountReturnsOverLimitPlansToPending() = runBlocking {
        seed(plan("a"), OVER_LIMIT, serverVersion = null)

        store.finishPage(cursor = 3, hasMore = false, livePlans = 100, limit = 100, nowMs = 10)
        assertEquals(OVER_LIMIT.name, row("a")?.sync_state)

        store.finishPage(cursor = 4, hasMore = false, livePlans = 99, limit = 100, nowMs = 20)
        assertEquals(PENDING.name, row("a")?.sync_state)
        assertEquals(4, store.checkpoint().cursor)
        assertEquals(20, store.checkpoint().lastPullAtMs)
    }

    @Test
    fun aPageWithMoreToComeKeepsTheLastPullTime() = runBlocking {
        store.finishPage(cursor = 3, hasMore = false, livePlans = 0, limit = 100, nowMs = 10)
        store.finishPage(cursor = 50, hasMore = true, livePlans = 0, limit = 80, nowMs = 20)

        assertEquals(10, store.checkpoint().lastPullAtMs)
        assertEquals(50, store.checkpoint().cursor)
        assertEquals(80, store.checkpoint().planLimit)
    }

    @Test
    fun droppingSyncedPlansKeepsTheRestAndResetsTheCursor() = runBlocking {
        store.adoptAccount("me")
        seed(plan("synced"), SYNCED, serverVersion = 3)
        seed(plan("pending"), PENDING, serverVersion = 2)
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("gone", 2, null))
        store.finishPage(cursor = 9, hasMore = false, livePlans = 2, limit = 100, nowMs = 50)

        store.dropSyncedPlans("me")

        assertNull(row("synced"))
        assertEquals(2L, row("pending")?.server_version)
        assertEquals(ElectricityPlanDeleteEntity("gone", 2, null), pendingDelete("gone"))
        assertEquals(0, store.checkpoint().cursor)
        assertEquals("me", store.checkpoint().ownerId)
    }

    @Test
    fun clearingRemovesEveryPlanDeleteAndCheckpoint() = runBlocking {
        store.adoptAccount("me")
        seed(plan("a"), PENDING, serverVersion = null)
        db.electricityPlanDao().upsertPendingDelete(ElectricityPlanDeleteEntity("gone", 2, null))

        store.clearAll()

        assertNull(row("a"))
        assertNull(pendingDelete("gone"))
        assertEquals(PlanSyncCheckpoint(), store.checkpoint())
    }

    @Test
    fun attemptsAndInvalidBatchesAreRecorded() = runBlocking {
        seed(plan("a"), PENDING, serverVersion = null, unacked = "h")

        store.markAttempt(failed = true)
        store.markInvalid(listOf("a"))

        assertTrue(store.checkpoint().lastAttemptFailed)
        assertTrue(store.observeCheckpoint().first().lastAttemptFailed)
        assertEquals(INVALID.name, row("a")?.sync_state)
        // A push that may have landed stays recognisable as this phone's own write.
        assertEquals("h", row("a")?.unacked_hashes)
        store.markAttempt(failed = false)
        assertFalse(store.checkpoint().lastAttemptFailed)
    }

    @Test
    fun aSaveAfterAPullReplacedTheOpenPlanGoesToAConflictCopy() = runBlocking {
        seed(plan("a", name = "Base"), SYNCED, serverVersion = 3)
        guard.open("a")
        val theirs = plan("a", name = "Base", elements = 9, updatedAtMs = 800)
        store.applyChanges(listOf(live(theirs, 4)))

        val save = SaveElectricityPlanUseCase(
            plans,
            FixedClock(1_000),
            guard = guard,
            conflictName = { "$it (conflict)" },
        )
        val edited = plan("a", name = "Base", elements = 1)
        save(edited)
        save(edited.copy(elements = edited.elements + edited.elements))

        assertEquals(theirs, decoded("a"))
        assertEquals(SYNCED.name, row("a")?.sync_state)
        val copy = decoded("copy1")!!
        assertEquals("Base (conflict)", copy.name)
        assertEquals(2, copy.elements.size)
        assertEquals(PENDING.name, row("copy1")?.sync_state)
    }

    @Test
    fun aSaveAfterAPullDeletedTheOpenPlanGoesToAConflictCopy() = runBlocking {
        seed(plan("a", name = "Base"), SYNCED, serverVersion = 3)
        guard.open("a")
        store.applyChanges(listOf(tombstone("a", 4)))

        val save = SaveElectricityPlanUseCase(
            plans,
            FixedClock(1_000),
            guard = guard,
            conflictName = { "$it (conflict)" },
        )
        save(plan("a", name = "Base", elements = 1))

        assertNull(row("a"))
        assertEquals("Base (conflict)", decoded("copy1")?.name)
    }

    @Test
    fun aConflictOnTheOpenPlanSendsTheEditorsSavesToTheCopy() = runBlocking {
        seed(plan("a", name = "Base", elements = 1), PENDING, serverVersion = 3)
        guard.open("a")
        val theirs = plan("a", name = "Base", elements = 9)
        store.applyChanges(listOf(live(theirs, 4)))

        SaveElectricityPlanUseCase(plans, FixedClock(1_000), guard, { "$it (conflict)" })(
            plan("a", name = "Base", elements = 2),
        )

        assertEquals(theirs, decoded("a"))
        assertEquals(2, decoded("copy1")?.elements?.size)
        assertEquals(1, conflicts)
    }

    @Test
    fun aPageThatLandsAfterSignOutLeavesTheResetCursor() = runBlocking {
        val run = store.adoptAccount("me")
        seed(plan("a"), SYNCED, serverVersion = 4)

        store.dropSyncedPlans("me")
        store.applyChanges(listOf(live(plan("b"), 7)), epoch = run)
        store.finishPage(cursor = 9, hasMore = false, livePlans = 2, limit = 100, nowMs = 50,
            epoch = run)
        store.markAttempt(failed = true, epoch = run)

        assertEquals(0, store.checkpoint().cursor)
        assertFalse(store.checkpoint().lastAttemptFailed)
        assertNull(row("b"))
    }

    @Test
    fun answersThatLandAfterClearingAreDropped() = runBlocking {
        val run = store.adoptAccount("me")
        seed(plan("a"), PENDING, serverVersion = null)
        val pushed = store.nextPush(maxCount = 20, maxBytes = 1_048_576)

        store.clearAll()
        store.applyResults(
            pushed,
            listOf(PlanPushOutcome("a", PlanPushStatus.APPLIED, 3, null)),
            epoch = run,
        )
        store.applyChanges(listOf(live(plan("b"), 7)), epoch = run)

        assertNull(row("a"))
        assertNull(row("b"))
    }

    @Test
    fun signingOutOfAnAccountThatDoesNotOwnThePlansDropsNothing() = runBlocking {
        store.adoptAccount("guest")
        seed(plan("a"), SYNCED, serverVersion = 4)
        store.finishPage(cursor = 9, hasMore = false, livePlans = 1, limit = 100, nowMs = 50)

        store.dropSyncedPlans("full")

        assertEquals(4L, row("a")?.server_version)
    }
}
