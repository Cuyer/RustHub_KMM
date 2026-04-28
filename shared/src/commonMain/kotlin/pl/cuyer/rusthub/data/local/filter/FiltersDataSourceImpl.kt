package pl.cuyer.rusthub.data.local.filter

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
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
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.flowOn
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class FiltersDataSourceImpl(
    db: RustHubDatabase
) : FiltersDataSource, Queries(db) {

    override fun getFilters(): Flow<ServerQuery?> {
        return flow {
            ensureDefaultFilters()
            emitAll(
                queries
                    .getFilters(DEFAULT_KEY)
                    .asFlow()
                    .mapToOneOrNull(Dispatchers.IO)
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
            val exists = safeQuery(null) {
                queries.getFilters(DEFAULT_KEY).executeAsOneOrNull()
            }
            if (exists == null) {
                safeExecute {
                    val payload = PayloadJson.encodeToString(ServerQuery().toPayload())
                    queries.upsertFilters(id = DEFAULT_KEY, payload = payload)
                }
            }
        }
    }

    override suspend fun upsertFilters(filters: ServerQuery) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val payload = PayloadJson.encodeToString(filters.toPayload())
                queries.upsertFilters(id = DEFAULT_KEY, payload = payload)
            }
        }
    }

    override suspend fun clearFilters() {
        withContext(Dispatchers.IO) { safeExecute { queries.clearFilters() } }
    }
}
