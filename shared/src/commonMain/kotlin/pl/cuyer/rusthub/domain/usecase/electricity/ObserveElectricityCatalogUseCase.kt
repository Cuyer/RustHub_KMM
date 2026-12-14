package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource

/** The offline catalog; empty until the first download succeeds (Plan 3's empty state). */
class ObserveElectricityCatalogUseCase(private val dataSource: ElectricityCatalogDataSource) {
    operator fun invoke(): Flow<List<ElectricityComponent>> = dataSource.observeCatalog()
}
