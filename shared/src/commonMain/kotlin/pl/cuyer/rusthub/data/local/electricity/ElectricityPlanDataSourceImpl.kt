package pl.cuyer.rusthub.data.local.electricity

import database.ElectricityPlanDeleteEntity
import database.ElectricityPlanEntity
import database.ElectricityPlanRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanCodec
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * The plans as the player edits them. Every player write marks the plan PENDING for sync and,
 * once it lands, calls [onLocalChange] so a sync can be scheduled; a write that changes
 * nothing (a plan already gone) calls nothing.
 */
class ElectricityPlanDataSourceImpl(
    db: RustHubDatabase,
    private val onLocalChange: () -> Unit = {},
) : ElectricityPlanDataSource, Queries(db) {
    private val planDao = db.electricityPlanDao()

    override fun observePlans(): Flow<List<ElectricityPlanSummary>> {
        return planDao.observeRows()
            .map { rows -> rows.map { it.toSummary() } }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun getPlan(id: String): PlanDecodeResult? {
        return withContext(Dispatchers.IO) {
            safeQueryAsync<PlanDecodeResult?>(null) {
                planDao.get(id)?.let { ElectricityPlanCodec.decode(it.payload) }
            }
        }
    }

    override suspend fun insert(plan: ElectricityPlan, imported: Boolean): Boolean {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(false) {
                planDao.insert(
                    ElectricityPlanEntity(
                        id = plan.id,
                        name = plan.name,
                        updated_at = plan.updatedAtMs,
                        element_count = plan.elements.size.toLong(),
                        imported = imported,
                        payload = ElectricityPlanCodec.encode(plan),
                    ),
                )
                true
            }
        }.also { if (it) onLocalChange() }
    }

    override suspend fun update(plan: ElectricityPlan): PlanWriteResult {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(PlanWriteResult.FAILED) {
                writeTransaction {
                    // An UPDATE, never an upsert: a save that lands after a delete changes
                    // nothing. The stored name stays, so a rename is never undone.
                    val stored = planDao.get(plan.id)
                    if (stored == null) {
                        PlanWriteResult.GONE
                    } else {
                        rewrite(plan.copy(name = stored.name))
                        PlanWriteResult.SAVED
                    }
                }
            }
        }.also { if (it == PlanWriteResult.SAVED) onLocalChange() }
    }

    override suspend fun rename(id: String, name: String, updatedAtMs: Long): PlanWriteResult {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(PlanWriteResult.FAILED) {
                writeTransaction {
                    val stored = planDao.get(id)?.let { ElectricityPlanCodec.decode(it.payload) }
                    when (stored) {
                        null -> PlanWriteResult.GONE
                        is PlanDecodeResult.Decoded -> {
                            rewrite(stored.plan.copy(name = name, updatedAtMs = updatedAtMs))
                            PlanWriteResult.SAVED
                        }
                        else -> PlanWriteResult.REFUSED
                    }
                }
            }
        }.also { if (it == PlanWriteResult.SAVED) onLocalChange() }
    }

    /**
     * A plan the server knows, or one whose push is still unanswered, leaves a pending delete
     * so the server hears about it and a later pull cannot bring the plan back.
     */
    override suspend fun delete(id: String) {
        val deleted = withContext(Dispatchers.IO) {
            safeQueryAsync(false) {
                writeTransaction {
                    val stored = planDao.get(id)
                    if (stored != null &&
                        (stored.server_version != null || stored.unacked_hashes != null)
                    ) {
                        planDao.upsertPendingDelete(
                            ElectricityPlanDeleteEntity(
                                id = id,
                                server_version = stored.server_version,
                                unacked_hashes = stored.unacked_hashes,
                            ),
                        )
                    }
                    planDao.delete(id)
                    stored != null
                }
            }
        }
        if (deleted) onLocalChange()
    }

    override suspend fun saveCopy(
        plan: ElectricityPlan,
        copyId: String,
        name: String,
    ): PlanWriteResult {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(PlanWriteResult.FAILED) {
                writeTransaction {
                    val stored = planDao.get(copyId)
                    if (stored == null) {
                        val copy = plan.copy(id = copyId, name = name)
                        planDao.insert(
                            ElectricityPlanEntity(
                                id = copyId,
                                name = name,
                                updated_at = copy.updatedAtMs,
                                element_count = copy.elements.size.toLong(),
                                imported = false,
                                payload = ElectricityPlanCodec.encode(copy),
                            ),
                        )
                    } else {
                        rewrite(plan.copy(id = copyId, name = stored.name))
                    }
                    PlanWriteResult.SAVED
                }
            }
        }.also { if (it == PlanWriteResult.SAVED) onLocalChange() }
    }

    private suspend fun rewrite(plan: ElectricityPlan) {
        planDao.update(
            id = plan.id,
            name = plan.name,
            updatedAt = plan.updatedAtMs,
            elementCount = plan.elements.size.toLong(),
            payload = ElectricityPlanCodec.encode(plan),
        )
    }
}

private fun ElectricityPlanRow.toSummary(): ElectricityPlanSummary =
    ElectricityPlanSummary(
        id = id,
        name = name,
        updatedAtMs = updated_at,
        elementCount = element_count.toInt(),
        imported = imported,
        syncState = PlanSyncState.entries.firstOrNull { it.name == sync_state }
            ?: PlanSyncState.PENDING,
    )
