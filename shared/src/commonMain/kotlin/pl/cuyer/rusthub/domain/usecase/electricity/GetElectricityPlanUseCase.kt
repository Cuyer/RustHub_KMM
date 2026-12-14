package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource

/** One saved plan, or null when no plan has this id. */
class GetElectricityPlanUseCase(private val dataSource: ElectricityPlanDataSource) {
    suspend operator fun invoke(id: String): PlanDecodeResult? = dataSource.getPlan(id)
}
