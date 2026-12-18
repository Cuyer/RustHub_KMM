package pl.cuyer.rusthub.domain.repository.electricity.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult

/** The player's saved electricity plans (spec §2). */
interface ElectricityPlanDataSource {
    /** Newest change first. */
    fun observePlans(): Flow<List<ElectricityPlanSummary>>

    /** Null when no plan has this id. */
    suspend fun getPlan(id: String): PlanDecodeResult?

    /**
     * A new row; [imported] marks a plan that came from a link (Plan 4). False when the
     * database refused it, a repeated id included, so an import gives the plan a fresh
     * `randomElectricityId()`.
     */
    suspend fun insert(plan: ElectricityPlan, imported: Boolean): Boolean

    /**
     * Rewrites an existing plan's content and keeps its stored name and imported flag. The
     * name has one writer, [rename], so an autosave carrying an older name never undoes a
     * rename. [PlanWriteResult.GONE] when the row is gone: a save never brings a plan back.
     */
    suspend fun update(plan: ElectricityPlan): PlanWriteResult

    /**
     * Sets a stored plan's [name], already normalized, reading and rewriting the plan in one
     * transaction so a save landing meanwhile is kept. [PlanWriteResult.REFUSED] for a plan
     * this app cannot read, which is never rewritten.
     */
    suspend fun rename(id: String, name: String, updatedAtMs: Long): PlanWriteResult

    suspend fun delete(id: String)

    /**
     * The editor's save after sync replaced or deleted the open plan: [plan] goes under
     * [copyId] named [name] as a new pending plan; once that copy exists, like [update] on it.
     */
    suspend fun saveCopy(plan: ElectricityPlan, copyId: String, name: String): PlanWriteResult
}
