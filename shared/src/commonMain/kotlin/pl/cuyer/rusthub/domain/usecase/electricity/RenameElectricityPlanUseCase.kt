package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Renames a stored plan. False for a blank name, a missing plan, or one this app cannot read:
 * the name lives inside the plan's JSON, so a plan from a newer app is never rewritten here.
 */
@OptIn(ExperimentalTime::class)
class RenameElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(id: String, name: String): Boolean {
        val normalized = ElectricityPlan.normalizeName(name) ?: return false
        val stored = dataSource.getPlan(id) as? PlanDecodeResult.Decoded ?: return false
        return dataSource.update(
            stored.plan.copy(name = normalized, updatedAtMs = clock.now().toEpochMilliseconds()),
        )
    }
}
