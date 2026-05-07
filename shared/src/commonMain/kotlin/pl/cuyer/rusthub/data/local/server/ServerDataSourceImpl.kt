package pl.cuyer.rusthub.data.local.server

import androidx.paging.PagingSource
import database.ServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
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
    private val serverDao = db.serverDao()
    private val cacheDao = db.serverQueryCacheDao()

    override suspend fun upsertServers(
        servers: List<ServerInfo>
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val cachedAt = Clock.System.now().toEpochMilliseconds()
                writeTransaction {
                    servers.forEach { info ->
                        val id = info.id ?: return@forEach
                        val listPayload = PayloadJson.encodeToString(info.toListPayload())
                        val detailPayload = PayloadJson.encodeToString(info.toDetailPayload())
                        serverDao.upsert(
                            ServerEntity(
                                id = id,
                                favourite = if (info.isFavorite == true) 1L else 0L,
                                subscribed = if (info.isSubscribed == true) 1L else 0L,
                                cached_at = cachedAt,
                                name = info.name ?: "Undefined",
                                server_ip = info.serverIp,
                                server_status = info.serverStatus.toEntity(),
                                server_flag = info.serverFlag.toEntity(),
                                list_payload = listPayload,
                                detail_payload = detailPayload,
                            )
                        )
                    }
                }
            }
        }
    }

    override fun getServersPagingSource(
        cacheKey: String
    ): PagingSource<Int, ServerEntity> {
        return serverDao.findServersPagedFiltered(cacheKey)
    }

    override fun getServerById(serverId: Long): Flow<ServerInfo?> {
        return serverDao.observeById(serverId)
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
            safeExecuteAsync {
                writeTransaction {
                    cacheDao.clearResults()
                    cacheDao.clearCaches()
                    serverDao.clear()
                }
            }
        }
    }

    override suspend fun hasServers(): Boolean {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(false) { serverDao.count() > 0L }
        }
    }

    override suspend fun updateFavourite(serverId: Long, isFavourite: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                serverDao.updateFavourite(
                    id = serverId,
                    favourite = if (isFavourite) 1L else 0L,
                )
            }
        }
    }

    override suspend fun updateSubscription(serverId: Long, isSubscribed: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                serverDao.updateSubscription(
                    id = serverId,
                    subscribed = if (isSubscribed) 1L else 0L,
                )
            }
        }
    }
}
