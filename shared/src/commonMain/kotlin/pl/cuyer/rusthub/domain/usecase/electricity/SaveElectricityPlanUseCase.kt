package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Stores the editor's plan with the time of the change. The stored name stays: rename is its
 * one writer, so an autosave carrying an older name never undoes a rename.
 * [PlanWriteResult.GONE] when the player deleted the plan meanwhile: a save never brings it
 * back. Plan 3 debounces the calls.
 */
@OptIn(ExperimentalTime::class)
class SaveElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(plan: ElectricityPlan): PlanWriteResult =
        dataSource.update(plan.copy(updatedAtMs = clock.now().toEpochMilliseconds()))
}
