package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import pl.cuyer.rusthub.domain.repository.electricity.local.PushedPlan
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityStorageCatalogDataSource
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Plans by id, each with its decode result and its imported flag; behaves like the Room one. */
class FakePlanDataSource : ElectricityPlanDataSource {
    val plans = LinkedHashMap<String, Pair<PlanDecodeResult, Boolean>>()

    /** Sync state per plan id, as the sync store keeps it; PENDING when absent. */
    val syncStates = mutableMapOf<String, PlanSyncState>()

    /** Every plan [update] was asked to write, in order, found or not. */
    val updateCalls = mutableListOf<ElectricityPlan>()

    fun stored(id: String): ElectricityPlan? =
        (plans[id]?.first as? PlanDecodeResult.Decoded)?.plan

    /** Bumped by every write, so [observePlans] emits again like Room's flow. */
    private val changes = MutableStateFlow(0)

    // Newest change first, like the DAO's ORDER BY updated_at DESC.
    override fun observePlans(): Flow<List<ElectricityPlanSummary>> = changes.map {
        plans.values
            .mapNotNull { (result, imported) ->
                (result as? PlanDecodeResult.Decoded)?.plan?.let { plan ->
                    ElectricityPlanSummary(
                        plan.id,
                        plan.name,
                        plan.updatedAtMs,
                        plan.elements.size,
                        imported,
                        syncStates[plan.id] ?: PlanSyncState.PENDING,
                    )
                }
            }
            .sortedByDescending { it.updatedAtMs }
    }

    override suspend fun getPlan(id: String): PlanDecodeResult? = plans[id]?.first

    override suspend fun insert(plan: ElectricityPlan, imported: Boolean): Boolean {
        // Room's @Insert refuses a repeated id.
        if (plan.id in plans) return false
        plans[plan.id] = PlanDecodeResult.Decoded(plan) to imported
        changes.value++
        return true
    }

    override suspend fun update(plan: ElectricityPlan): PlanWriteResult {
        updateCalls += plan
        val (stored, imported) = plans[plan.id] ?: return PlanWriteResult.GONE
        // The stored name stays: rename is its one writer.
        val name = (stored as? PlanDecodeResult.Decoded)?.plan?.name ?: plan.name
        plans[plan.id] = PlanDecodeResult.Decoded(plan.copy(name = name)) to imported
        changes.value++
        return PlanWriteResult.SAVED
    }

    override suspend fun rename(id: String, name: String, updatedAtMs: Long): PlanWriteResult {
        val (stored, imported) = plans[id] ?: return PlanWriteResult.GONE
        val plan = (stored as? PlanDecodeResult.Decoded)?.plan ?: return PlanWriteResult.REFUSED
        val renamed = plan.copy(name = name, updatedAtMs = updatedAtMs)
        plans[id] = PlanDecodeResult.Decoded(renamed) to imported
        changes.value++
        return PlanWriteResult.SAVED
    }

    override suspend fun delete(id: String) {
        plans.remove(id)
        changes.value++
    }

    override suspend fun saveCopy(
        plan: ElectricityPlan,
        copyId: String,
        name: String,
    ): PlanWriteResult {
        val stored = (plans[copyId]?.first as? PlanDecodeResult.Decoded)?.plan
        plans[copyId] = PlanDecodeResult.Decoded(
            plan.copy(id = copyId, name = stored?.name ?: name),
        ) to false
        changes.value++
        return PlanWriteResult.SAVED
    }
}

/** The cached catalog; a replace emits again, like Room's flow. */
class FakeCatalogDataSource(cached: List<ElectricityComponent>) : ElectricityCatalogDataSource {
    private val state = MutableStateFlow(cached)

    var cached: List<ElectricityComponent>
        get() = state.value
        set(value) {
            state.value = value
        }

    override fun observeCatalog(): Flow<List<ElectricityComponent>> = state

    override suspend fun replaceCatalog(components: List<ElectricityComponent>) {
        cached = components
    }
}

/** The cached storage lists; a replace emits again, like Room's flow. */
class FakeStorageCatalogDataSource(
    cached: StorageCatalog = StorageCatalog.Empty,
) : ElectricityStorageCatalogDataSource {
    private val state = MutableStateFlow(cached)
    var replaced = 0

    val cached: StorageCatalog get() = state.value

    override fun observeStorage(): Flow<StorageCatalog> = state

    override suspend fun replaceStorage(catalog: StorageCatalog) {
        replaced++
        state.value = catalog
    }
}

/** Answers every download with [result] and records the language it was asked for. */
class FakeCatalogRepository(
    var result: Result<List<ElectricityComponent>>,
    var storageResult: Result<StorageCatalog> = Result.Error(IllegalStateException("offline")),
) : ElectricityCatalogRepository {
    val asked = mutableListOf<Language>()
    val storageAsked = mutableListOf<Language>()

    override fun getCatalog(language: Language): Flow<Result<List<ElectricityComponent>>> =
        flow {
            asked += language
            emit(result)
        }

    override fun getStorageCatalog(language: Language): Flow<Result<StorageCatalog>> = flow {
        storageAsked += language
        emit(storageResult)
    }
}

@OptIn(ExperimentalTime::class)
class FixedClock(private val ms: Long) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(ms)
}

/** Counts sync requests, as the scheduler hosts would see them. */
class FakePlanSyncScheduler : ElectricityPlanSyncScheduler {
    var scheduled = 0
    var syncedNow = 0
    var cancelled = 0

    override fun schedule() {
        scheduled++
    }

    override fun syncNow() {
        syncedNow++
    }

    override fun cancel() {
        cancelled++
    }
}

/** The sync store's checkpoint and pending flag; the rest belongs to the Room tests. */
class FakePlanSyncStore(
    checkpoint: PlanSyncCheckpoint = PlanSyncCheckpoint(),
    var pending: Boolean = false,
) : ElectricityPlanSyncStore {
    val checkpointState = MutableStateFlow(checkpoint)
    var cleared = 0
    var droppedSynced = 0

    override suspend fun checkpoint(): PlanSyncCheckpoint = checkpointState.value

    override fun observeCheckpoint(): Flow<PlanSyncCheckpoint> = checkpointState

    override suspend fun adoptAccount(ownerId: String): Long = 0

    override fun syncEpoch(): Long = 0

    override suspend fun nextPush(maxCount: Int, maxBytes: Int): List<PushedPlan> = emptyList()

    override suspend fun applyResults(
        pushed: List<PushedPlan>,
        results: List<PlanPushOutcome>,
        epoch: Long?,
    ) = Unit

    override suspend fun applyChanges(changes: List<RemotePlan>, epoch: Long?) = Unit

    override suspend fun finishPage(
        cursor: Long,
        hasMore: Boolean,
        livePlans: Int,
        limit: Int,
        nowMs: Long,
        epoch: Long?,
    ) = Unit

    override suspend fun markAttempt(failed: Boolean, epoch: Long?) {
        checkpointState.value = checkpointState.value.copy(lastAttemptFailed = failed)
    }

    override suspend fun markInvalid(ids: List<String>) = Unit

    override suspend fun hasPendingWork(): Boolean = pending

    override suspend fun dropSyncedPlans(leavingOwnerId: String) {
        droppedSynced++
    }

    override suspend fun clearAll() {
        cleared++
    }
}
