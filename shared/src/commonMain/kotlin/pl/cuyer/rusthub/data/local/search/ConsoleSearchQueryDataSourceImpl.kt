package pl.cuyer.rusthub.data.local.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toDomain
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.repository.search.ConsoleSearchQueryDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class ConsoleSearchQueryDataSourceImpl(
    db: RustHubDatabase
) : ConsoleSearchQueryDataSource, Queries(db) {
    private val consoleSearchQueryDao = db.consoleSearchQueryDao()

    override fun getQueries(): Flow<List<SearchQuery>> {
        return consoleSearchQueryDao.observe()
            .map { list -> list.map { it.toDomain() } }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun upsertQuery(query: SearchQuery) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                consoleSearchQueryDao.upsert(
                    query = query.query,
                    timestamp = query.timestamp.toString(),
                )
            }
        }
    }

    override suspend fun clearQueries() {
        withContext(Dispatchers.IO) { safeExecuteAsync { consoleSearchQueryDao.clear() } }
    }

    override suspend fun deleteByQuery(query: String) {
        withContext(Dispatchers.IO) { safeExecuteAsync { consoleSearchQueryDao.deleteByQuery(query) } }
    }
}
