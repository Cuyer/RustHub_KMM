package pl.cuyer.rusthub.data.local.cache

import database.ServerQueryCacheEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.data.local.mapper.toServerInfo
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
                if (isActiveFirstPageUnchanged(cacheKey, existing, validServers, endReached)) {
                    if (!updateMetadataWhenUnchanged) {
                        return@safeExecute
                    }
                    queries.upsertServerQueryCache(
                        cache_key = cacheKey,
                        last_success_at = syncedAt.toString(),
                        sync_state = if (endReached) {
                            DataSyncState.DONE.name
                        } else {
                            existing?.sync_state ?: DataSyncState.SYNCING.name
                        },
                        active_generation = existing?.active_generation ?: 0L,
                        next_page = existing?.next_page ?: 0L,
                        end_reached = endReached
                    )
                    return@safeExecute
                }
                queries.transaction {
                    queries.deleteServerResultsForGeneration(
                        cache_key = cacheKey,
                        generation = generation
                    )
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
                queries.transaction {
                    val existingIds = queries.getServerIdsForGeneration(
                        cache_key = cacheKey,
                        generation = existing.active_generation
                    ).executeAsList().toMutableSet()

                    val newServers = validServers.filter { (serverId, _) ->
                        existingIds.add(serverId)
                    }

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
        val uniqueById = LinkedHashMap<Long, ServerInfo>()
        servers.forEach { info ->
            val serverId = info.id ?: return@forEach
            if (!uniqueById.containsKey(serverId)) {
                uniqueById[serverId] = info
            }
        }
        return uniqueById.map { (serverId, info) -> serverId to info }
    }

    private fun isActiveFirstPageUnchanged(
        cacheKey: String,
        existing: ServerQueryCacheEntity?,
        servers: List<Pair<Long, ServerInfo>>,
        endReached: Boolean
    ): Boolean {
        if (existing == null || existing.sync_state == DataSyncState.FAILED.name) {
            return false
        }
        if ((existing.end_reached == 1L) != endReached) {
            return false
        }

        val activeFirstPage = queries.findServersPagedFiltered(
            cache_key = cacheKey,
            limit = servers.size.toLong(),
            offset = 0L
        ).executeAsList()
        if (activeFirstPage.size != servers.size) {
            return false
        }

        return activeFirstPage.zip(servers).all { (entity, server) ->
            val (serverId, info) = server
            entity.id == serverId && entity.toServerInfo() == info.normalizedForStorage()
        }
    }

    private fun ServerInfo.normalizedForStorage(): ServerInfo {
        return copy(
            name = name ?: "Undefined",
            modded = modded == true,
            isOfficial = isOfficial == true,
            blueprints = blueprints == true,
            kits = kits == true,
            pve = pve == true,
            isPremium = isPremium == true,
            isFavorite = isFavorite == true,
            isSubscribed = isSubscribed == true
        )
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
