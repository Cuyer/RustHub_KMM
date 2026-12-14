package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Renames a stored plan, reading and rewriting it in one transaction so an autosave landing
 * meanwhile is kept. [PlanWriteResult.REFUSED] for a blank name or a plan this app cannot read:
 * the name lives inside the plan's JSON, so a plan from a newer app is never rewritten here.
 */
@OptIn(ExperimentalTime::class)
class RenameElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(id: String, name: String): PlanWriteResult {
        val normalized = ElectricityPlan.normalizeName(name) ?: return PlanWriteResult.REFUSED
        return dataSource.rename(id, normalized, clock.now().toEpochMilliseconds())
    }
}
