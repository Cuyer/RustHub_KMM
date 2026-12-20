package pl.cuyer.rusthub.domain.repository.electricity

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/** The electricity planner's component catalog, downloaded from the RustHub API. */
interface ElectricityCatalogRepository {
    /** One emission: every component the app can represent, named in [language]. */
    fun getCatalog(language: Language): Flow<Result<List<ElectricityComponent>>>

    /** One emission: the industrial parts' containers and items, named in [language]. */
    fun getStorageCatalog(language: Language): Flow<Result<StorageCatalog>>
}
