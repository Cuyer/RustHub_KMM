package pl.cuyer.rusthub.data.local.cache

import database.ServerQueryCacheEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.DataSyncState
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import kotlin.time.Instant

class ServerQueryCacheDataSourceImpl(
    db: RustHubDatabase
) : Queries(db), ServerQueryCacheDataSource {

    override suspend fun getMetadata(cacheKey: String): ServerQueryCacheMetadata? {
        return withContext(Dispatchers.IO) {
            safeQuery(null) {
                queries.getServerQueryCache(cache_key = cacheKey).executeAsOneOrNull()?.toMetadata()
            }
        }
    }

    override suspend fun getActiveResultCount(cacheKey: String): Long {
        return withContext(Dispatchers.IO) {
            safeQuery(0L) {
                queries.countServerResultsForActiveCache(cache_key = cacheKey).executeAsOne()
            }
        }
    }

    override suspend fun markFailed(cacheKey: String) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val existing = queries.getServerQueryCache(cache_key = cacheKey).executeAsOneOrNull()
                queries.upsertServerQueryCache(
                    cache_key = cacheKey,
                    last_success_at = existing?.last_success_at,
                    sync_state = DataSyncState.FAILED.name,
                    active_generation = existing?.active_generation ?: 0L,
                    next_page = existing?.next_page ?: 0L,
                    end_reached = existing?.end_reached == 1L
                )
            }
        }
    }

    override suspend fun replaceResults(
        cacheKey: String,
        servers: List<ServerInfo>,
        pageSize: Int,
        totalPages: Int,
        syncedAt: Instant,
        updateMetadataWhenUnchanged: Boolean
    ) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val existing = queries.getServerQueryCache(cache_key = cacheKey).executeAsOneOrNull()
                val generation = (existing?.active_generation ?: 0L) + 1L
                val endReached = totalPages <= 1
                val validServers = uniqueServersById(servers)
                // NOTE: previous implementation probed the active first page row-by-row to
                // skip writes when nothing changed. The probe itself ran the page query,
                // doubling read work on every refresh; on active server lists the no-change
                // path was rare. Always taking the write path is cheaper end-to-end now
                // that the inserts use ON CONFLICT and we drop the redundant pre-delete.
                queries.transaction {
                    // The new generation has no rows yet, so the legacy
                    // deleteServerResultsForGeneration(generation) was a guaranteed no-op.
                    // Dropped. Stale rows are removed in a single shot at the end.
                    validServers.forEachIndexed { index, (serverId, info) ->
                        upsertServer(info)
                        queries.insertServerResult(
                            cache_key = cacheKey,
                            generation = generation,
                            position = index.toLong(),
                            server_id = serverId
                        )
                    }
                    queries.upsertServerQueryCache(
                        cache_key = cacheKey,
                        last_success_at = syncedAt.toString(),
                        sync_state = if (endReached) {
                            DataSyncState.DONE.name
                        } else {
                            DataSyncState.SYNCING.name
                        },
                        active_generation = generation,
                        next_page = if (endReached) 0L else 1L,
                        end_reached = endReached
                    )
                    queries.deleteStaleServerResults(
                        cache_key = cacheKey,
                        active_generation = generation
                    )
                }
            }
        }
    }

    override suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ServerInfo>,
        pageSize: Int,
        totalPages: Int,
        syncedAt: Instant
    ) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val existing = queries.getServerQueryCache(cache_key = cacheKey).executeAsOneOrNull()
                    ?: return@safeExecute
                val endReached = page >= totalPages - 1
                val positionOffset = page.toLong() * pageSize.toLong()
                val validServers = uniqueServersById(servers)

                // Read existing IDs OUTSIDE the write transaction so we don't keep the
                // write lock held while doing the dedup read. SQLDelight uses a single
                // writable connection, so any time spent inside `transaction { ... }`
                // blocks the paging-source reads that scrolling triggers.
                val existingIds = queries.getServerIdsForGeneration(
                    cache_key = cacheKey,
                    generation = existing.active_generation
                ).executeAsList().toHashSet()

                val newServers = validServers.filter { (serverId, _) ->
                    existingIds.add(serverId)
                }

                if (newServers.isEmpty()) {
                    // No new rows means we can skip the write transaction entirely and
                    // just refresh metadata in a single statement — saves the entire
                    // upsert loop on cached/duplicate API responses.
                    queries.upsertServerQueryCache(
                        cache_key = cacheKey,
                        last_success_at = syncedAt.toString(),
                        sync_state = if (endReached) {
                            DataSyncState.DONE.name
                        } else {
                            DataSyncState.SYNCING.name
                        },
                        active_generation = existing.active_generation,
                        next_page = if (endReached) 0L else (page + 1).toLong(),
                        end_reached = endReached
                    )
                    return@safeExecute
                }

                queries.transaction {
                    newServers.forEachIndexed { index, (serverId, info) ->
                        upsertServer(info)
                        queries.insertServerResult(
                            cache_key = cacheKey,
                            generation = existing.active_generation,
                            position = positionOffset + index.toLong(),
                            server_id = serverId
                        )
                    }
                    queries.upsertServerQueryCache(
                        cache_key = cacheKey,
                        last_success_at = syncedAt.toString(),
                        sync_state = if (endReached) {
                            DataSyncState.DONE.name
                        } else {
                            DataSyncState.SYNCING.name
                        },
                        active_generation = existing.active_generation,
                        next_page = if (endReached) 0L else (page + 1).toLong(),
                        end_reached = endReached
                    )
                }
            }
        }
    }

    override suspend fun clearAll() {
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

    private fun upsertServer(info: ServerInfo) {
        val serverId = info.id ?: return
        queries.upsertServers(
            id = serverId,
            name = info.name ?: "Undefined",
            wipe = info.wipe?.toString(),
            ranking = info.ranking,
            modded = info.modded == true,
            playerCount = info.playerCount,
            capacity = info.serverCapacity,
            mapName = info.mapName.toEntity(),
            cycle = info.cycle,
            serverFlag = info.serverFlag.toEntity(),
            region = info.region.toEntity(),
            maxGroup = info.maxGroup,
            difficulty = info.difficulty.toEntity(),
            wipeSchedule = info.wipeSchedule.toEntity(),
            isOfficial = info.isOfficial == true,
            ip = info.serverIp,
            description = info.description,
            server_status = info.serverStatus.toEntity(),
            wipe_type = info.wipeType.toEntity(),
            blueprints = info.blueprints == true,
            kits = info.kits == true,
            decay = info.decay?.toDouble(),
            upkeep = info.upkeep?.toDouble(),
            rates = info.rates?.toLong(),
            seed = info.seed,
            mapSize = info.mapSize?.toLong(),
            mapImage = info.mapImage,
            averageFps = info.averageFps,
            pve = info.pve == true,
            website = info.website,
            isPremium = info.isPremium == true,
            monuments = info.monuments?.toLong(),
            mapUrl = info.mapUrl,
            headerImage = info.headerImage,
            favourite = info.isFavorite == true,
            subscribed = info.isSubscribed == true,
            nextWipe = info.nextWipe?.toString(),
            nextMapWipe = info.nextMapWipe?.toString()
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
