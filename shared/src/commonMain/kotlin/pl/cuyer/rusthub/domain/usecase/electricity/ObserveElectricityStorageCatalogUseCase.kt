package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityStorageCatalogDataSource

/** The offline storage lists; empty until the first download succeeds. */
class ObserveElectricityStorageCatalogUseCase(
    private val dataSource: ElectricityStorageCatalogDataSource,
) {
    operator fun invoke(): Flow<StorageCatalog> = dataSource.observeStorage()
}
