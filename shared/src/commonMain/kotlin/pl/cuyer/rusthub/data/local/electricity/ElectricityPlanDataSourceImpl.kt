package pl.cuyer.rusthub.data.local.electricity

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
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class ElectricityPlanDataSourceImpl(
    db: RustHubDatabase,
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

    override suspend fun insert(plan: ElectricityPlan, imported: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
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
            }
        }
    }

    override suspend fun update(plan: ElectricityPlan): Boolean {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(false) {
                // An UPDATE, never an upsert: a save that lands after a delete changes nothing.
                planDao.update(
                    id = plan.id,
                    name = plan.name,
                    updatedAt = plan.updatedAtMs,
                    elementCount = plan.elements.size.toLong(),
                    payload = ElectricityPlanCodec.encode(plan),
                ) > 0
            }
        }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) { safeExecuteAsync { planDao.delete(id) } }
    }
}

private fun ElectricityPlanRow.toSummary(): ElectricityPlanSummary =
    ElectricityPlanSummary(
        id = id,
        name = name,
        updatedAtMs = updated_at,
        elementCount = element_count.toInt(),
        imported = imported,
    )
