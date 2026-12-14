package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.randomElectricityId
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** A new empty plan, the player's own; null when the name is blank. */
@OptIn(ExperimentalTime::class)
class CreateElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
    private val newId: () -> String = ::randomElectricityId,
) {
    suspend operator fun invoke(name: String): ElectricityPlan? {
        val normalized = ElectricityPlan.normalizeName(name) ?: return null
        val now = clock.now().toEpochMilliseconds()
        val plan = ElectricityPlan(
            id = newId(),
            name = normalized,
            createdAtMs = now,
            updatedAtMs = now,
        )
        dataSource.insert(plan, imported = false)
        return plan
    }
}
