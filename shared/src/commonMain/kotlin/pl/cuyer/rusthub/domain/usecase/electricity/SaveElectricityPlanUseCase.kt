package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Stores an edited plan with the time of the change. False when the plan is gone: a save that
 * lands after a delete never brings the plan back. Plan 3 debounces the calls.
 */
@OptIn(ExperimentalTime::class)
class SaveElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(plan: ElectricityPlan): Boolean =
        dataSource.update(plan.copy(updatedAtMs = clock.now().toEpochMilliseconds()))
}
