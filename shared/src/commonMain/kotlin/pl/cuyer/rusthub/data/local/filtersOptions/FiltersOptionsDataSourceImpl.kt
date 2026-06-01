package pl.cuyer.rusthub.data.local.filtersOptions

import database.FiltersOptionsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Constants.DEFAULT_KEY
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toDomain
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.FiltersOptions
import pl.cuyer.rusthub.domain.repository.filtersOptions.FiltersOptionsDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class FiltersOptionsDataSourceImpl(
    db: RustHubDatabase
) : Queries(db), FiltersOptionsDataSource {
    private val filtersOptionsDao = db.filtersOptionsDao()

    override suspend fun upsertFiltersOptions(filtersOptions: FiltersOptions) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                filtersOptionsDao.upsert(
                    FiltersOptionsEntity(
                        id = DEFAULT_KEY,
                        options = Json.encodeToString(filtersOptions),
                    )
                )
            }
        }
    }

    override fun getFiltersOptions(): Flow<FiltersOptions> {
        return filtersOptionsDao
            .observe(DEFAULT_KEY)
            .map {  it.toDomain() }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun clearFiltersOptions() {
        withContext(Dispatchers.IO) {
            safeExecuteAsync { filtersOptionsDao.clear() }
        }
    }
}
