package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource

class DeleteElectricityPlanUseCase(private val dataSource: ElectricityPlanDataSource) {
    suspend operator fun invoke(id: String) = dataSource.delete(id)
}
