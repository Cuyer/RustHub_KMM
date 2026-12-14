package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.randomElectricityId
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * A copy of a stored plan under a new id and [name]. The copy is the player's own even when the
 * original came from a link. Null for a blank name, a missing plan, one this app cannot read,
 * or a copy the database refused.
 */
@OptIn(ExperimentalTime::class)
class DuplicateElectricityPlanUseCase(
    private val dataSource: ElectricityPlanDataSource,
    private val clock: Clock = Clock.System,
    private val newId: () -> String = ::randomElectricityId,
) {
    suspend operator fun invoke(id: String, name: String): ElectricityPlan? {
        val normalized = ElectricityPlan.normalizeName(name) ?: return null
        val source = dataSource.getPlan(id) as? PlanDecodeResult.Decoded ?: return null
        val now = clock.now().toEpochMilliseconds()
        val copy = source.plan.copy(
            id = newId(),
            name = normalized,
            createdAtMs = now,
            updatedAtMs = now,
        )
        return copy.takeIf { dataSource.insert(it, imported = false) }
    }
}
