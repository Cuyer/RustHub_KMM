package pl.cuyer.rusthub.data.local.cache

import database.ServerEntity
import database.ServerQueryCacheEntity
import database.ServerResultEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.data.local.mapper.toDetailPayload
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.data.local.mapper.toListPayload
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.DataSyncState
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import kotlin.time.Instant

class ServerQueryCacheDataSourceImpl(
    db: RustHubDatabase
) : Queries(db), ServerQueryCacheDataSource {
    private val serverDao = db.serverDao()
    private val cacheDao = db.serverQueryCacheDao()

    override suspend fun getMetadata(cacheKey: String): ServerQueryCacheMetadata? {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(null) {
                cacheDao.get(cacheKey)?.toMetadata()
            }
        }
    }

    override suspend fun getActiveResultCount(cacheKey: String): Long {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(0L) {
                cacheDao.countActiveResults(cacheKey)
            }
        }
    }

    override fun observeResultCount(cacheKey: String): Flow<Int?> {
        return cacheDao.observeResultCount(cacheKey).map { it?.toInt() }
    }

    override suspend fun markFailed(cacheKey: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val existing = cacheDao.get(cacheKey)
                cacheDao.upsert(
                    ServerQueryCacheEntity(
                        cache_key = cacheKey,
                        last_success_at = existing?.last_success_at,
                        sync_state = DataSyncState.FAILED.name,
                        active_generation = existing?.active_generation ?: 0L,
                        next_page = existing?.next_page ?: 0L,
                        end_reached = existing?.end_reached ?: 0L,
                        total_items = existing?.total_items,
                    )
                )
            }
        }
    }

    override suspend fun replaceResults(
        cacheKey: String,
        servers: List<ServerInfo>,
        pageSize: Int,
        totalPages: Int,
        totalItems: Int,
        syncedAt: Instant,
        updateMetadataWhenUnchanged: Boolean
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val existing = cacheDao.get(cacheKey)
                val generation = (existing?.active_generation ?: 0L) + 1L
                val endReached = totalPages <= 1
                val validServers = uniqueServersById(servers)
                // NOTE: previous implementation probed the active first page row-by-row to
                // skip writes when nothing changed. The probe itself ran the page query,
                // doubling read work on every refresh; on active server lists the no-change
                // path was rare. Always taking the write path is cheaper end-to-end now
                // that the inserts use ON CONFLICT and we drop the redundant pre-delete.
                writeTransaction {
                    // The new generation has no rows yet, so the legacy
                    // deleteServerResultsForGeneration(generation) was a guaranteed no-op.
                    // Dropped. Stale rows are removed in a single shot at the end.
                    validServers.forEachIndexed { index, (serverId, info) ->
                        upsertServer(info, syncedAt)
                        cacheDao.upsertResult(
                            ServerResultEntity(
                                cache_key = cacheKey,
                                generation = generation,
                                position = index.toLong(),
                                server_id = serverId,
                            )
                        )
                    }
                    cacheDao.upsert(
                        ServerQueryCacheEntity(
                            cache_key = cacheKey,
                            last_success_at = syncedAt.toString(),
                            sync_state = if (endReached) {
                                DataSyncState.DONE.name
                            } else {
                                DataSyncState.SYNCING.name
                            },
                            active_generation = generation,
                            next_page = if (endReached) 0L else 1L,
                            end_reached = if (endReached) 1L else 0L,
                            total_items = totalItems.toLong(),
                        )
                    )
                    cacheDao.deleteStaleResults(cacheKey, generation)
                }
            }
        }
    }

    override suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ServerInfo>,
        totalPages: Int,
        totalItems: Int,
        syncedAt: Instant
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val existing = cacheDao.get(cacheKey)
                    ?: return@safeExecuteAsync
                val endReached = page >= totalPages - 1
                val validServers = uniqueServersById(servers)

                // Read existing IDs OUTSIDE the write transaction so we don't keep the
                // write lock held while doing the dedup read; keeping the transaction
                // scoped to actual writes also avoids blocking paging-source reads.
                val existingIds = cacheDao.getServerIdsForGeneration(
                    cacheKey = cacheKey,
                    generation = existing.active_generation,
                ).toHashSet()

                val newServers = validServers.filter { (serverId, _) ->
                    existingIds.add(serverId)
                }

                if (newServers.isEmpty()) {
                    // No new rows means we can skip the write transaction entirely and
                    // just refresh metadata in a single statement — saves the entire
                    // upsert loop on cached/duplicate API responses.
                    cacheDao.upsert(
                        ServerQueryCacheEntity(
                            cache_key = cacheKey,
                            last_success_at = syncedAt.toString(),
                            sync_state = if (endReached) {
                                DataSyncState.DONE.name
                            } else {
                                DataSyncState.SYNCING.name
                            },
                            active_generation = existing.active_generation,
                            next_page = if (endReached) 0L else (page + 1).toLong(),
                            end_reached = if (endReached) 1L else 0L,
                            total_items = totalItems.toLong(),
                        )
                    )
                    return@safeExecuteAsync
                }

                writeTransaction {
                    // After the end of what is listed, not page x size: a follow adds a row
                    // past the loaded pages, and a counted offset would land on it.
                    val firstPosition = cacheDao.nextPosition(cacheKey, existing.active_generation)
                    newServers.forEachIndexed { index, (serverId, info) ->
                        upsertServer(info, syncedAt)
                        cacheDao.upsertResult(
                            ServerResultEntity(
                                cache_key = cacheKey,
                                generation = existing.active_generation,
                                position = firstPosition + index,
                                server_id = serverId,
                            )
                        )
                    }
                    cacheDao.upsert(
                        ServerQueryCacheEntity(
                            cache_key = cacheKey,
                            last_success_at = syncedAt.toString(),
                            sync_state = if (endReached) {
                                DataSyncState.DONE.name
                            } else {
                                DataSyncState.SYNCING.name
                            },
                            active_generation = existing.active_generation,
                            next_page = if (endReached) 0L else (page + 1).toLong(),
                            end_reached = if (endReached) 1L else 0L,
                            total_items = totalItems.toLong(),
                        )
                    )
                }
            }
        }
    }

    override suspend fun clearAll() {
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

    override suspend fun removeServerFromCachesWithFilter(serverId: Long, filterName: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                cacheDao.removeServerFromCachesWithFilter(
                    serverId = serverId,
                    cacheKeyPattern = "%|filter=$filterName"
                )
            }
        }
    }

    override suspend fun addServerToCachesWithFilter(serverId: Long, filterName: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val pattern = "%|filter=$filterName"
                val caches = cacheDao.getCachesByPattern(pattern)
                if (caches.isEmpty()) return@safeExecuteAsync

                writeTransaction {
                    caches.forEach { cache ->
                        // Read existing IDs for the active generation and skip if already present
                        val existingIds = cacheDao.getServerIdsForGeneration(
                            cacheKey = cache.cache_key,
                            generation = cache.active_generation,
                        ).toHashSet()

                        // If server already present, skip
                        if (!existingIds.add(serverId)) return@forEach

                        cacheDao.upsertResult(
                            ServerResultEntity(
                                cache_key = cache.cache_key,
                                generation = cache.active_generation,
                                // Not the row count: an unfollow leaves a gap, and the
                                // count would then land on the last row and replace it.
                                position = cacheDao.nextPosition(
                                    cacheKey = cache.cache_key,
                                    generation = cache.active_generation,
                                ),
                                server_id = serverId,
                            )
                        )
                    }
                }
            }
        }
    }

    private fun uniqueServersById(servers: List<ServerInfo>): List<Pair<Long, ServerInfo>> {
        val uniqueById = LinkedHashMap<Long, ServerInfo>(servers.size)
        servers.forEach { info ->
            val serverId = info.id ?: return@forEach
            if (!uniqueById.containsKey(serverId)) {
                uniqueById[serverId] = info
            }
        }
        val out = ArrayList<Pair<Long, ServerInfo>>(uniqueById.size)
        uniqueById.forEach { (serverId, info) -> out.add(serverId to info) }
        return out
    }

    private suspend fun upsertServer(info: ServerInfo, syncedAt: Instant) {
        val serverId = info.id ?: return
        serverDao.upsert(
            ServerEntity(
                id = serverId,
                favourite = if (info.isFavorite == true) 1L else 0L,
                subscribed = if (info.isSubscribed == true) 1L else 0L,
                cached_at = syncedAt.toEpochMilliseconds(),
                name = info.name ?: "Undefined",
                server_ip = info.serverIp,
                server_status = info.serverStatus.toEntity(),
                server_flag = info.serverFlag.toEntity(),
                list_payload = PayloadJson.encodeToString(info.toListPayload()),
                detail_payload = PayloadJson.encodeToString(info.toDetailPayload()),
            )
        )
    }
}

private fun ServerQueryCacheEntity.toMetadata(): ServerQueryCacheMetadata {
    return ServerQueryCacheMetadata(
        cacheKey = cache_key,
        lastSuccessAt = last_success_at?.let(Instant::parse),
        syncState = DataSyncState.valueOf(sync_state),
        activeGeneration = active_generation,
        nextPage = next_page.toInt(),
        endReached = end_reached == 1L
    )
}
