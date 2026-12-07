package pl.cuyer.rusthub.domain.repository.console

import androidx.paging.PagingSource
import database.ConsoleServerEntity
import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata
import kotlin.time.Instant

/** The console list's offline cache, shaped like PC's [ServerQueryCacheDataSource]. */
interface ConsoleServerCacheDataSource {
    suspend fun getMetadata(cacheKey: String): ServerQueryCacheMetadata?
    suspend fun getActiveResultCount(cacheKey: String): Long

    /** Total matches the backend reported for the key; null while unknown. */
    fun observeResultCount(cacheKey: String): Flow<Int?>
    suspend fun markFailed(cacheKey: String)

    /** Writes page 0 as a new generation, then drops the older ones. */
    suspend fun replaceResults(
        cacheKey: String,
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    )

    /** Adds [page] to the active generation, skipping servers it already lists. */
    suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    )

    fun pagingSource(cacheKey: String): PagingSource<Int, ConsoleServerEntity>
    suspend fun getServer(hashId: String): ConsoleServer?

    /** Refreshes one server's row from the details screen; list membership is untouched. */
    suspend fun upsertServer(server: ConsoleServer)
    suspend fun deleteServer(hashId: String)

    /**
     * Records a follow change: sets the row's favourite flag, drops an unfollowed server from
     * the cached Favourites lists, and marks those lists stale so they refetch.
     */
    suspend fun onFollowChanged(hashId: String, following: Boolean)
    suspend fun clearAll()
}
