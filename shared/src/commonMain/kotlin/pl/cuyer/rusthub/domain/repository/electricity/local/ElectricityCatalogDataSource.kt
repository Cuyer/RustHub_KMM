package pl.cuyer.rusthub.domain.repository.electricity.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent

/** The electricity planner's offline copy of the component catalog (spec §1). */
interface ElectricityCatalogDataSource {
    /** The cached catalog by short name; empty until the first download succeeds. */
    fun observeCatalog(): Flow<List<ElectricityComponent>>

    /** Swaps the whole cache in one transaction: observers see the old list, then the new. */
    suspend fun replaceCatalog(components: List<ElectricityComponent>)
}
