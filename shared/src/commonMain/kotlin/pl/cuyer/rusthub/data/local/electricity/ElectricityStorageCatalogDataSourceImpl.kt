package pl.cuyer.rusthub.data.local.electricity

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityStorageCatalogDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class ElectricityStorageCatalogDataSourceImpl(
    db: RustHubDatabase,
) : ElectricityStorageCatalogDataSource, Queries(db) {
    private val storageDao = db.electricityStorageDao()

    override fun observeStorage(): Flow<StorageCatalog> {
        return combine(storageDao.observeContainers(), storageDao.observeItems()) { boxes, items ->
            StorageCatalog(
                containers = boxes.mapNotNull { it.toContainerOrNull() }
                    .associateBy { it.shortName },
                items = items.mapNotNull { it.toItemOrNull() }.associateBy { it.shortName },
            )
        }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun replaceStorage(catalog: StorageCatalog) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                // One transaction: an open editor never sees one list swapped and not the other.
                writeTransaction {
                    storageDao.clearContainers()
                    storageDao.clearItems()
                    storageDao.insertContainers(catalog.containers.values.map { it.toEntity() })
                    storageDao.insertItems(catalog.items.values.map { it.toEntity() })
                }
            }
        }
    }
}
