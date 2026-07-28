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
import pl.cuyer.rusthub.domain.repository.search.SearchQueryDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class SearchQueryDataSourceImpl(
    db: RustHubDatabase
) : SearchQueryDataSource, Queries(db) {
    private val searchQueryDao = db.searchQueryDao()

    override fun getQueries(): Flow<List<SearchQuery>> {
        return searchQueryDao.observe()
            .map { list ->
                list.map {
                    it.toDomain()
                }
            }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun upsertQuery(query: SearchQuery) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                searchQueryDao.upsert(
                    query = query.query,
                    timestamp = query.timestamp.toString(),
                )
                // The table had no pruning, so it grew for the life of the
                // install. Trimming on write keeps it bounded without needing
                // a separate job.
                searchQueryDao.trimTo(MAX_HISTORY_ENTRIES)
            }
        }
    }

    override suspend fun clearQueries() {
        withContext(Dispatchers.IO) { safeExecuteAsync { searchQueryDao.clear() } }
    }

    override suspend fun deleteByQuery(query: String) {
        withContext(Dispatchers.IO) { safeExecuteAsync { searchQueryDao.deleteByQuery(query) } }
    }

    private companion object {
        const val MAX_HISTORY_ENTRIES = 20
    }

}
