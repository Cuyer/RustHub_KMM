package pl.cuyer.rusthub.domain.repository.electricity.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/** The offline copy of the industrial parts' containers and items (spec B1). */
interface ElectricityStorageCatalogDataSource {
    /** Both cached lists; empty until the first download. */
    fun observeStorage(): Flow<StorageCatalog>

    /** Swaps both lists in one transaction. */
    suspend fun replaceStorage(catalog: StorageCatalog)
}
