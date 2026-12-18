package pl.cuyer.rusthub.domain.repository.electricity

import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncOutcome

/** `POST /electricity/plans/sync`: pushes [push] and pulls the changes above [cursor]. */
interface ElectricityPlanSyncRepository {
    /** Never throws except for cancellation. */
    suspend fun sync(cursor: Long, push: List<PlanPushEntry>): PlanSyncOutcome
}
