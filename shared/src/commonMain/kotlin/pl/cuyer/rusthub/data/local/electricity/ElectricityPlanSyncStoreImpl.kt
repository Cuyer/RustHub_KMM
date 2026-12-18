package pl.cuyer.rusthub.data.local.electricity

import kotlin.concurrent.Volatile
import database.ElectricityPlanDeleteEntity
import database.ElectricityPlanEntity
import database.ElectricityPlanSyncStateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.randomElectricityId
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.domain.model.electricity.sync.LocalPlanSnapshot
import pl.cuyer.rusthub.domain.model.electricity.sync.PendingDeleteSnapshot
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushStatus
import pl.cuyer.rusthub.domain.model.electricity.sync.Reconciliation
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlanState
import pl.cuyer.rusthub.domain.model.electricity.sync.canonicalPlanJson
import pl.cuyer.rusthub.domain.model.electricity.sync.conflictCopyName
import pl.cuyer.rusthub.domain.model.electricity.sync.planHash
import pl.cuyer.rusthub.domain.model.electricity.sync.planHeaderOf
import pl.cuyer.rusthub.domain.model.electricity.sync.reconcile
import pl.cuyer.rusthub.domain.model.electricity.sync.withIdAndName
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import pl.cuyer.rusthub.domain.repository.electricity.local.PushedPlan
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Executes the rules of [reconcile] on the stored plans. Errors are not swallowed: the sync
 * work retries a run that failed, and a half-applied answer is rolled back by its transaction.
 *
 * [conflictName] formats a conflict copy's name ("%1$s (conflict)"); [onConflict] counts a kept
 * conflict for analytics; [onInvalid] reports a plan the server refused, by id and reason only.
 */
class ElectricityPlanSyncStoreImpl(
    db: RustHubDatabase,
    private val guard: ElectricityPlanEditGuard,
    private val newId: () -> String = ::randomElectricityId,
    private val conflictName: (String) -> String,
    private val onConflict: () -> Unit,
    private val onInvalid: (id: String, reason: String?) -> Unit = ::reportInvalidPlan,
) : ElectricityPlanSyncStore, Queries(db) {

    private val dao = db.electricityPlanSyncDao()

    // Changed only inside write transactions, which run one at a time.
    @Volatile
    private var epoch = 0L

    override fun syncEpoch(): Long = epoch

    /** Inside a write transaction only: whether [runEpoch] may still write. */
    private fun current(runEpoch: Long?): Boolean = runEpoch == null || runEpoch == epoch

    override suspend fun checkpoint(): PlanSyncCheckpoint = io {
        dao.getCheckpoint()?.toCheckpoint() ?: PlanSyncCheckpoint()
    }

    override fun observeCheckpoint(): Flow<PlanSyncCheckpoint> =
        dao.observeCheckpoint().map { it?.toCheckpoint() ?: PlanSyncCheckpoint() }

    override suspend fun adoptAccount(ownerId: String): Long = io {
        writeTransaction {
            if (dao.getCheckpoint()?.owner_id != ownerId) {
                epoch++
                dao.forgetServerState()
                dao.deleteAllPendingDeletes()
                dao.upsertCheckpoint(PlanSyncCheckpoint(ownerId = ownerId).toEntity())
            }
            epoch
        }
    }

    override suspend fun nextPush(maxCount: Int, maxBytes: Int): List<PushedPlan> = io {
        writeTransaction {
            val taken = mutableListOf<PushedPlan>()
            for (delete in dao.pendingDeletes()) {
                if (taken.size >= maxCount) return@writeTransaction taken
                taken += PushedPlan(
                    PlanPushEntry(delete.id, delete.server_version, deleted = true, payload = null),
                    hash = null,
                )
            }
            var bytes = 0
            for (id in dao.pendingPlanIds()) {
                if (taken.size >= maxCount) break
                val row = dao.getPlan(id) ?: continue
                val payload = canonicalPlanJson(row.payload)
                val size = payload?.encodeToByteArray()?.size ?: Int.MAX_VALUE
                if (payload == null || size > MAX_PLAN_BYTES) {
                    dao.setState(id, PlanSyncState.INVALID.name)
                    onInvalid(id, if (payload == null) "not a JSON object" else "too large")
                    continue
                }
                if (taken.any { it.hash != null } && bytes + size > maxBytes) break
                val hash = planHash(payload)
                val unacked = hashesOf(row.unacked_hashes)
                if (unacked.lastOrNull() != hash) {
                    dao.setUnacked(id, joinHashes((unacked - hash + hash).takeLast(MAX_UNACKED)))
                }
                bytes += size
                taken += PushedPlan(PlanPushEntry(id, row.server_version, false, payload), hash)
            }
            taken
        }
    }

    override suspend fun applyResults(
        pushed: List<PushedPlan>,
        results: List<PlanPushOutcome>,
        epoch: Long?,
    ) {
        val byId = pushed.associateBy { it.entry.id }
        io {
            guard.withLock {
                writeTransaction {
                    if (!current(epoch)) return@writeTransaction
                    for (result in results) {
                        val sent = byId[result.id] ?: continue
                        if (sent.entry.deleted) {
                            applyDeleteResult(result)
                        } else {
                            applyPlanResult(result, sent)
                        }
                    }
                }
            }
        }
    }

    override suspend fun applyChanges(changes: List<RemotePlan>, epoch: Long?) = io {
        guard.withLock {
            writeTransaction {
                if (!current(epoch)) return@writeTransaction
                for (change in changes) settle(change, fromConflict = false)
            }
        }
    }

    override suspend fun finishPage(
        cursor: Long,
        hasMore: Boolean,
        livePlans: Int,
        limit: Int,
        nowMs: Long,
        epoch: Long?,
    ) = io {
        writeTransaction {
            if (!current(epoch)) return@writeTransaction
            val stored = dao.getCheckpoint()?.toCheckpoint() ?: PlanSyncCheckpoint()
            val updated = stored.copy(
                cursor = cursor,
                planLimit = limit,
                lastPullAtMs = if (hasMore) stored.lastPullAtMs else nowMs,
            )
            dao.upsertCheckpoint(updated.toEntity())
            if (livePlans < limit) dao.releaseOverLimit()
        }
    }

    override suspend fun markAttempt(failed: Boolean, epoch: Long?) = io {
        writeTransaction {
            if (!current(epoch)) return@writeTransaction
            val stored = dao.getCheckpoint()?.toCheckpoint() ?: PlanSyncCheckpoint()
            dao.upsertCheckpoint(stored.copy(lastAttemptFailed = failed).toEntity())
        }
    }

    override suspend fun markInvalid(ids: List<String>) = io {
        if (ids.isNotEmpty()) dao.markInvalid(ids)
    }

    override suspend fun hasPendingWork(): Boolean = io { dao.pendingCount() > 0 }

    override suspend fun dropSyncedPlans(leavingOwnerId: String) = io {
        writeTransaction {
            epoch++
            val stored = dao.getCheckpoint()?.toCheckpoint() ?: PlanSyncCheckpoint()
            // Synced with another account (or never): not the leaving account's to take.
            if (stored.ownerId != leavingOwnerId) return@writeTransaction
            dao.deleteSyncedPlans()
            dao.upsertCheckpoint(stored.copy(cursor = 0, lastPullAtMs = 0).toEntity())
        }
    }

    override suspend fun clearAll() = io {
        writeTransaction {
            epoch++
            dao.deleteAllPlans()
            dao.deleteAllPendingDeletes()
            dao.deleteCheckpoint()
        }
    }

    private suspend fun applyPlanResult(result: PlanPushOutcome, sent: PushedPlan) {
        val id = result.id
        val row = dao.getPlan(id) ?: return
        when (result.status) {
            PlanPushStatus.APPLIED -> {
                val version = result.version ?: return
                val unchanged = payloadHash(row.payload) == sent.hash
                dao.markServerVersion(id, version, stateFor(stillPending = !unchanged))
            }
            PlanPushStatus.CONFLICT -> {
                val current = result.current
                if (current == null) {
                    dao.markServerVersion(id, null, PlanSyncState.PENDING.name)
                } else {
                    settle(current, fromConflict = true)
                }
            }
            PlanPushStatus.LIMIT -> dao.setState(id, PlanSyncState.OVER_LIMIT.name)
            PlanPushStatus.INVALID -> {
                dao.setState(id, PlanSyncState.INVALID.name)
                onInvalid(id, result.reason)
            }
        }
    }

    private suspend fun applyDeleteResult(result: PlanPushOutcome) {
        val current = result.current
        when {
            result.status == PlanPushStatus.APPLIED -> dao.deletePendingDelete(result.id)
            result.status == PlanPushStatus.CONFLICT && current == null ->
                dao.deletePendingDelete(result.id)
            result.status == PlanPushStatus.CONFLICT && current != null ->
                settle(current, fromConflict = true)
            // A delete carries no plan, so the server has no reason to refuse it; keep it.
            else -> Unit
        }
    }

    /** Applies one server state of a plan; inside [guard] and a write transaction. */
    private suspend fun settle(remote: RemotePlan, fromConflict: Boolean) {
        val id = remote.id
        val row = dao.getPlan(id)
        val delete = if (row == null) dao.getPendingDelete(id) else null
        val decision = reconcile(
            local = row?.let {
                LocalPlanSnapshot(
                    syncState = stateOf(it.sync_state),
                    serverVersion = it.server_version,
                    unackedHashes = hashesOf(it.unacked_hashes),
                    payloadHash = payloadHash(it.payload),
                )
            },
            pendingDelete = delete?.let {
                PendingDeleteSnapshot(it.server_version, hashesOf(it.unacked_hashes))
            },
            remote = RemotePlanState(
                version = remote.version,
                deleted = remote.deleted,
                payloadHash = remote.payload?.let(::payloadHash),
            ),
            fromConflict = fromConflict,
        )
        when (decision) {
            Reconciliation.Ignore -> Unit
            Reconciliation.TakeRemote -> {
                takeRemote(remote, row)
                if (guard.isOpen(id) && guard.copyIdFor(id) == null) guard.redirect(id, newId())
            }
            is Reconciliation.OwnWrite ->
                dao.markServerVersion(id, decision.version, stateFor(decision.stillPending))
            Reconciliation.Conflict -> {
                val local = row ?: return
                val copyId = newId()
                val copyName = conflictCopyName(local.name, conflictName)
                val copyPayload = withIdAndName(local.payload, copyId, copyName) ?: return
                dao.upsertPlan(
                    local.copy(
                        id = copyId,
                        name = copyName,
                        payload = copyPayload,
                        server_version = null,
                        sync_state = PlanSyncState.PENDING.name,
                        unacked_hashes = null,
                    ),
                )
                takeRemote(remote, local)
                onConflict()
                if (guard.isOpen(id)) guard.redirect(id, copyId)
            }
            Reconciliation.RestoreRemote -> {
                dao.deletePendingDelete(id)
                takeRemote(remote, null)
            }
            is Reconciliation.RebaseDelete -> dao.upsertPendingDelete(
                ElectricityPlanDeleteEntity(id, decision.version, unacked_hashes = null),
            )
            Reconciliation.DropDelete -> dao.deletePendingDelete(id)
        }
    }

    /** The server's state replaces [local]; the imported flag stays this phone's. */
    private suspend fun takeRemote(remote: RemotePlan, local: ElectricityPlanEntity?) {
        val payload = remote.payload
        if (remote.deleted || payload == null) {
            dao.deletePlan(remote.id)
            return
        }
        val header = planHeaderOf(payload) ?: return
        dao.upsertPlan(
            ElectricityPlanEntity(
                id = remote.id,
                name = header.name,
                updated_at = header.updatedAtMs,
                element_count = header.elementCount.toLong(),
                imported = local?.imported ?: false,
                payload = payload,
                server_version = remote.version,
                sync_state = PlanSyncState.SYNCED.name,
                unacked_hashes = null,
            ),
        )
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private companion object {
        /** The backend's cap on one plan (§5.1), counted on the compact UTF-8 text. */
        const val MAX_PLAN_BYTES = 262_144
        const val MAX_UNACKED = 5

        fun stateFor(stillPending: Boolean): String =
            if (stillPending) PlanSyncState.PENDING.name else PlanSyncState.SYNCED.name

        fun stateOf(text: String): PlanSyncState =
            PlanSyncState.entries.firstOrNull { it.name == text } ?: PlanSyncState.PENDING

        fun payloadHash(payload: String): String = planHash(canonicalPlanJson(payload) ?: payload)

        fun hashesOf(text: String?): List<String> =
            text?.split(',')?.filter { it.isNotEmpty() }.orEmpty()

        fun joinHashes(hashes: List<String>): String? =
            hashes.takeIf { it.isNotEmpty() }?.joinToString(",")
    }
}

private fun ElectricityPlanSyncStateEntity.toCheckpoint() = PlanSyncCheckpoint(
    ownerId = owner_id,
    cursor = cursor,
    lastPullAtMs = last_pull_at,
    lastAttemptFailed = last_attempt_failed,
    planLimit = plan_limit,
)

private fun PlanSyncCheckpoint.toEntity() = ElectricityPlanSyncStateEntity(
    id = 0,
    owner_id = ownerId,
    cursor = cursor,
    last_pull_at = lastPullAtMs,
    last_attempt_failed = lastAttemptFailed,
    plan_limit = planLimit,
)

/** Ids and the server's reason only: plan content never reaches Crashlytics. */
private fun reportInvalidPlan(id: String, reason: String?) {
    CrashReporter.recordException(
        IllegalStateException("Electricity plan $id refused by sync: ${reason ?: "no reason"}"),
    )
}
