package pl.cuyer.rusthub.data.local.server

import androidx.paging.PagingSource
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import app.cash.sqldelight.paging3.QueryPagingSource
import database.ServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.data.local.mapper.toDetailPayload
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.data.local.mapper.toListPayload
import pl.cuyer.rusthub.data.local.mapper.toServerInfo
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class ServerDataSourceImpl(
    db: RustHubDatabase
) : ServerDataSource, Queries(db) {

    override suspend fun upsertServers(
        servers: List<ServerInfo>
    ) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val cachedAt = Clock.System.now().toEpochMilliseconds()
                queries.transaction {
                    servers.forEach { info ->
                        val id = info.id ?: return@forEach
                        val listPayload = PayloadJson.encodeToString(info.toListPayload())
                        val detailPayload = PayloadJson.encodeToString(info.toDetailPayload())
                        queries.upsertServers(
                            id = id,
                            favourite = info.isFavorite == true,
                            subscribed = info.isSubscribed == true,
                            cached_at = cachedAt,
                            name = info.name ?: "Undefined",
                            server_ip = info.serverIp,
                            server_status = info.serverStatus.toEntity(),
                            server_flag = info.serverFlag.toEntity(),
                            list_payload = listPayload,
                            detail_payload = detailPayload,
                        )
                    }
                }
            }
        }
    }

    override fun getServersPagingSource(
        cacheKey: String
    ): PagingSource<Int, ServerEntity> {
        val pagingSource: PagingSource<Int, ServerEntity> = QueryPagingSource(
            countQuery = queries.countPagedServersFiltered(
                cache_key = cacheKey
            ),
            transacter = queries,
            context = Dispatchers.IO,
            queryProvider = { limit: Long, offset: Long ->
                queries.findServersPagedFiltered(
                    cache_key = cacheKey,
                    limit = limit,
                    offset = offset
                )
            }
        )
        return pagingSource
    }

    override fun getServerById(serverId: Long): Flow<ServerInfo?> {
        return queries.getServerById(serverId)
            .asFlow()
            .mapToOneOrNull(Dispatchers.IO)
            .map { it?.toServerInfo() }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun deleteServers() {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.transaction {
                    queries.clearServerResults()
                    queries.clearServerQueryCaches()
                    queries.clearServers()
                }
            }
        }
    }

    override suspend fun hasServers(): Boolean {
        return withContext(Dispatchers.IO) {
            safeQuery(false) { queries.countServers().executeAsOne() > 0L }
        }
    }

    override suspend fun updateFavourite(serverId: Long, isFavourite: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.updateFavourite(id = serverId, favourite = isFavourite)
            }
        }
    }

    override suspend fun updateSubscription(serverId: Long, isSubscribed: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.updateSubscription(id = serverId, subscribed = isSubscribed)
            }
        }
    }
}
