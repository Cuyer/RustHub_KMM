package pl.cuyer.rusthub.data.local.electricity

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class ElectricityCatalogDataSourceImpl(
    db: RustHubDatabase,
) : ElectricityCatalogDataSource, Queries(db) {
    private val componentDao = db.electricityComponentDao()

    override fun observeCatalog(): Flow<List<ElectricityComponent>> {
        return componentDao.observe()
            .map { rows -> rows.mapNotNull { it.toComponentOrNull() } }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun replaceCatalog(components: List<ElectricityComponent>) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                // One transaction: an open editor never sees the empty table in between.
                writeTransaction {
                    componentDao.clear()
                    componentDao.insertAll(components.map { it.toEntity() })
                }
            }
        }
    }
}
