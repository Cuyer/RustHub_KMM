package pl.cuyer.rusthub.data.local.filter

import database.FiltersEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.Constants.DEFAULT_KEY
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.data.local.mapper.toPayload
import pl.cuyer.rusthub.data.local.mapper.toServerQuery
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.repository.filters.FiltersDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class FiltersDataSourceImpl(
    db: RustHubDatabase
) : FiltersDataSource, Queries(db) {
    private val filtersDao = db.filtersDao()

    override fun getFilters(): Flow<ServerQuery?> {
        return flow {
            ensureDefaultFilters()
            emitAll(
                filtersDao
                    .observe(DEFAULT_KEY)
                    .map { it?.toServerQuery() }
                    .flowOn(Dispatchers.Default)
                    .catch { e ->
                        e.rethrowIfCancellation()
                        CrashReporter.recordException(e)
                        throw e
                    }
            )
        }
    }

    override suspend fun ensureDefaultFilters() {
        withContext(Dispatchers.IO) {
            val exists = safeQueryAsync(null) {
                filtersDao.get(DEFAULT_KEY)
            }
            if (exists == null) {
                safeExecuteAsync {
                    val payload = PayloadJson.encodeToString(ServerQuery.Default.toPayload())
                    filtersDao.upsert(FiltersEntity(id = DEFAULT_KEY, payload = payload))
                }
            }
        }
    }

    override suspend fun upsertFilters(filters: ServerQuery) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val payload = PayloadJson.encodeToString(filters.toPayload())
                filtersDao.upsert(FiltersEntity(id = DEFAULT_KEY, payload = payload))
            }
        }
    }

    override suspend fun clearFilters() {
        withContext(Dispatchers.IO) { safeExecuteAsync { filtersDao.clear() } }
    }
}
