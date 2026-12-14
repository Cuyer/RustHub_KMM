package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource

/** The plans list, newest change first. */
class ObserveElectricityPlansUseCase(private val dataSource: ElectricityPlanDataSource) {
    operator fun invoke(): Flow<List<ElectricityPlanSummary>> = dataSource.observePlans()
}
