package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.domain.model.electricity.sync.conflictCopyName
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
 *
 * When sync replaced or deleted the plan open in the editor, [guard] redirects its saves to a
 * conflict copy named by [conflictName] ("%1$s (conflict)"), so the other phone's version stays.
 */
@OptIn(ExperimentalTime::class)
class SaveElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
    private val guard: ElectricityPlanEditGuard = ElectricityPlanEditGuard(),
    private val conflictName: (String) -> String = { it },
) {
    suspend operator fun invoke(plan: ElectricityPlan): PlanWriteResult = guard.withLock {
        val stamped = plan.copy(updatedAtMs = clock.now().toEpochMilliseconds())
        when (val copyId = guard.copyIdFor(plan.id)) {
            null -> dataSource.update(stamped)
            else -> dataSource.saveCopy(
                stamped,
                copyId,
                conflictCopyName(plan.name, conflictName),
            )
        }
    }
}
