package pl.cuyer.rusthub.data.local.cache

import androidx.paging.PagingSource
import database.ConsoleQueryCacheEntity
import database.ConsoleResultEntity
import database.ConsoleServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.payload.toDomain
import pl.cuyer.rusthub.data.local.payload.toEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.DataSyncState
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata
import pl.cuyer.rusthub.domain.model.cacheKeyPattern
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import kotlin.time.Clock
import kotlin.time.Instant

/** Console counterpart of [ServerQueryCacheDataSourceImpl], with the same write semantics. */
class ConsoleServerCacheDataSourceImpl(
    db: RustHubDatabase,
) : Queries(db), ConsoleServerCacheDataSource {
    private val serverDao = db.consoleServerDao()
    private val cacheDao = db.consoleQueryCacheDao()

    private val _committedFollows = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val committedFollows: StateFlow<Map<String, Boolean>> = _committedFollows.asStateFlow()

    override suspend fun getMetadata(cacheKey: String): ServerQueryCacheMetadata? =
        withContext(Dispatchers.IO) {
            safeQueryAsync(null) { cacheDao.get(cacheKey)?.toMetadata() }
        }

    override suspend fun getActiveResultCount(cacheKey: String): Long =
        withContext(Dispatchers.IO) {
            safeQueryAsync(0L) { cacheDao.countActiveResults(cacheKey) }
        }

    override fun observeResultCount(cacheKey: String): Flow<Int?> =
        cacheDao.observeResultCount(cacheKey).map { it?.toInt() }

    override suspend fun markFailed(cacheKey: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val existing = cacheDao.get(cacheKey)
                cacheDao.upsert(
                    ConsoleQueryCacheEntity(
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
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    val generation = (cacheDao.get(cacheKey)?.active_generation ?: 0L) + 1L
                    servers.distinctBy { it.hashId }.forEachIndexed { index, server ->
                        serverDao.upsert(server.toEntity(syncedAt))
                        cacheDao.upsertResult(
                            ConsoleResultEntity(
                                cache_key = cacheKey,
                                generation = generation,
                                position = index.toLong(),
                                hash_id = server.hashId,
                            )
                        )
                    }
                    cacheDao.upsert(
                        syncedMetadata(cacheKey, generation, page = 0, totalPages, totalItems, syncedAt)
                    )
                    cacheDao.deleteStaleResults(cacheKey, generation)
                }
            }
        }
    }

    override suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    val generation = cacheDao.get(cacheKey)?.active_generation
                        ?: return@writeTransaction
                    val listed = cacheDao.getHashIdsForGeneration(cacheKey, generation).toHashSet()
                    // After the end of what is listed, not page × size: unfollowing removes rows
                    // from a Favourites list, and a counted offset would land on the tail.
                    var position = cacheDao.nextPosition(cacheKey, generation)
                    servers.filter { listed.add(it.hashId) }.forEach { server ->
                        serverDao.upsert(server.toEntity(syncedAt))
                        cacheDao.upsertResult(
                            ConsoleResultEntity(
                                cache_key = cacheKey,
                                generation = generation,
                                position = position++,
                                hash_id = server.hashId,
                            )
                        )
                    }
                    cacheDao.upsert(
                        syncedMetadata(cacheKey, generation, page, totalPages, totalItems, syncedAt)
                    )
                }
            }
        }
    }

    override fun pagingSource(cacheKey: String): PagingSource<Int, ConsoleServerEntity> =
        serverDao.pagingSource(cacheKey)

    override suspend fun getServer(hashId: String): ConsoleServer? =
        withContext(Dispatchers.IO) {
            safeQueryAsync(null) { serverDao.get(hashId)?.toDomain(Clock.System.now()) }
        }

    override suspend fun upsertServer(server: ConsoleServer) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync { serverDao.upsert(server.toEntity(Clock.System.now())) }
        }
    }

    override suspend fun deleteServer(hashId: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    cacheDao.removeFromCaches(hashId, ALL_CONSOLE_KEYS)
                    serverDao.delete(hashId)
                }
            }
        }
    }

    override suspend fun onFollowChanged(hashId: String, following: Boolean) {
        // Before the write: the backend already committed the change, so the screens show it
        // even if the local write fails.
        _committedFollows.update { it + (hashId to following) }
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val favourites = ConsoleListTab.FAVOURITES.cacheKeyPattern()
                writeTransaction {
                    serverDao.setFavourite(hashId, if (following) 1L else 0L)
                    if (!following) cacheDao.removeFromCaches(hashId, favourites)
                    cacheDao.markCachesStale(favourites)
                }
            }
        }
    }

    override suspend fun clearAll() {
        _committedFollows.value = emptyMap()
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

    private fun syncedMetadata(
        cacheKey: String,
        generation: Long,
        page: Int,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    ): ConsoleQueryCacheEntity {
        val endReached = page >= totalPages - 1
        return ConsoleQueryCacheEntity(
            cache_key = cacheKey,
            last_success_at = syncedAt.toString(),
            sync_state = if (endReached) DataSyncState.DONE.name else DataSyncState.SYNCING.name,
            active_generation = generation,
            next_page = if (endReached) 0L else (page + 1).toLong(),
            end_reached = if (endReached) 1L else 0L,
            total_items = totalItems?.toLong(),
        )
    }

    private companion object {
        const val ALL_CONSOLE_KEYS = "console|%"
    }
}

private fun ConsoleQueryCacheEntity.toMetadata(): ServerQueryCacheMetadata = ServerQueryCacheMetadata(
    cacheKey = cache_key,
    lastSuccessAt = last_success_at?.let(Instant::parse),
    syncState = DataSyncState.valueOf(sync_state),
    activeGeneration = active_generation,
    nextPage = next_page.toInt(),
    endReached = end_reached == 1L,
)
