package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Plans by id, each with its decode result and its imported flag; behaves like the Room one. */
class FakePlanDataSource : ElectricityPlanDataSource {
    val plans = LinkedHashMap<String, Pair<PlanDecodeResult, Boolean>>()

    /** Every plan [update] was asked to write, in order, found or not. */
    val updateCalls = mutableListOf<ElectricityPlan>()

    fun stored(id: String): ElectricityPlan? =
        (plans[id]?.first as? PlanDecodeResult.Decoded)?.plan

    override fun observePlans(): Flow<List<ElectricityPlanSummary>> = flow {
        emit(
            plans.values.mapNotNull { (result, imported) ->
                (result as? PlanDecodeResult.Decoded)?.plan?.let { plan ->
                    ElectricityPlanSummary(
                        plan.id,
                        plan.name,
                        plan.updatedAtMs,
                        plan.elements.size,
                        imported,
                    )
                }
            },
        )
    }

    override suspend fun getPlan(id: String): PlanDecodeResult? = plans[id]?.first

    override suspend fun insert(plan: ElectricityPlan, imported: Boolean): Boolean {
        // Room's @Insert refuses a repeated id.
        if (plan.id in plans) return false
        plans[plan.id] = PlanDecodeResult.Decoded(plan) to imported
        return true
    }

    override suspend fun update(plan: ElectricityPlan): PlanWriteResult {
        updateCalls += plan
        val (stored, imported) = plans[plan.id] ?: return PlanWriteResult.GONE
        // The stored name stays: rename is its one writer.
        val name = (stored as? PlanDecodeResult.Decoded)?.plan?.name ?: plan.name
        plans[plan.id] = PlanDecodeResult.Decoded(plan.copy(name = name)) to imported
        return PlanWriteResult.SAVED
    }

    override suspend fun rename(id: String, name: String, updatedAtMs: Long): PlanWriteResult {
        val (stored, imported) = plans[id] ?: return PlanWriteResult.GONE
        val plan = (stored as? PlanDecodeResult.Decoded)?.plan ?: return PlanWriteResult.REFUSED
        val renamed = plan.copy(name = name, updatedAtMs = updatedAtMs)
        plans[id] = PlanDecodeResult.Decoded(renamed) to imported
        return PlanWriteResult.SAVED
    }

    override suspend fun delete(id: String) {
        plans.remove(id)
    }
}

class FakeCatalogDataSource(var cached: List<ElectricityComponent>) : ElectricityCatalogDataSource {
    override fun observeCatalog(): Flow<List<ElectricityComponent>> = flow { emit(cached) }

    override suspend fun replaceCatalog(components: List<ElectricityComponent>) {
        cached = components
    }
}

/** Answers every download with [result] and records the language it was asked for. */
class FakeCatalogRepository(
    var result: Result<List<ElectricityComponent>>,
) : ElectricityCatalogRepository {
    val asked = mutableListOf<Language>()

    override fun getCatalog(language: Language): Flow<Result<List<ElectricityComponent>>> =
        flow {
            asked += language
            emit(result)
        }
}

@OptIn(ExperimentalTime::class)
class FixedClock(private val ms: Long) : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(ms)
}
