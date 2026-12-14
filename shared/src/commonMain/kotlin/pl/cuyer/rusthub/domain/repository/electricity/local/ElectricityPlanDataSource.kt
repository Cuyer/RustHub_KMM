package pl.cuyer.rusthub.domain.repository.electricity.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult

/** The player's saved electricity plans (spec §2). */
interface ElectricityPlanDataSource {
    /** Newest change first. */
    fun observePlans(): Flow<List<ElectricityPlanSummary>>

    /** Null when no plan has this id. */
    suspend fun getPlan(id: String): PlanDecodeResult?

    /** A new row; [imported] marks a plan that came from a link (Plan 4). */
    suspend fun insert(plan: ElectricityPlan, imported: Boolean)

    /** Rewrites an existing row and keeps its imported flag; false when the row is gone. */
    suspend fun update(plan: ElectricityPlan): Boolean

    suspend fun delete(id: String)
}
