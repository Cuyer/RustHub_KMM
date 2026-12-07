package pl.cuyer.rusthub.data.sync.console

import androidx.paging.PagingSource
import database.ConsoleServerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.DataSyncState
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import kotlin.time.Instant

/** In-memory stand-in recording what the sync layer and the details use case write; Task 3 tests the real one. */
internal class FakeConsoleServerCache : ConsoleServerCacheDataSource {
    val metadata = mutableMapOf<String, ServerQueryCacheMetadata>()
    val activeRows = mutableMapOf<String, Long>()
    val replaced = mutableListOf<Replace>()
    val appended = mutableListOf<Append>()
    val failed = mutableListOf<String>()
    val servers = mutableMapOf<String, ConsoleServer>()
    val upserted = mutableListOf<ConsoleServer>()
    val deleted = mutableListOf<String>()

    data class Replace(val cacheKey: String, val hashIds: List<String>, val totalPages: Int, val totalItems: Int?)
    data class Append(val cacheKey: String, val page: Int, val hashIds: List<String>)

    fun seed(cacheKey: String, rows: Long, lastSuccessAt: Instant?, nextPage: Int = 1, endReached: Boolean = false) {
        activeRows[cacheKey] = rows
        metadata[cacheKey] = ServerQueryCacheMetadata(
            cacheKey = cacheKey,
            lastSuccessAt = lastSuccessAt,
            syncState = if (endReached) DataSyncState.DONE else DataSyncState.SYNCING,
            activeGeneration = 1,
            nextPage = nextPage,
            endReached = endReached,
        )
    }

    override suspend fun getMetadata(cacheKey: String) = metadata[cacheKey]
    override suspend fun getActiveResultCount(cacheKey: String) = activeRows[cacheKey] ?: 0L
    override fun observeResultCount(cacheKey: String): Flow<Int?> = MutableStateFlow(null)
    override suspend fun markFailed(cacheKey: String) {
        failed += cacheKey
    }

    override suspend fun replaceResults(
        cacheKey: String,
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    ) {
        replaced += Replace(cacheKey, servers.map { it.hashId }, totalPages, totalItems)
    }

    override suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ConsoleServer>,
        totalPages: Int,
        totalItems: Int?,
        syncedAt: Instant,
    ) {
        appended += Append(cacheKey, page, servers.map { it.hashId })
    }

    override fun pagingSource(cacheKey: String): PagingSource<Int, ConsoleServerEntity> =
        throw UnsupportedOperationException()

    override suspend fun getServer(hashId: String): ConsoleServer? = servers[hashId]
    override suspend fun upsertServer(server: ConsoleServer) {
        upserted += server
        servers[server.hashId] = server
    }
    override suspend fun deleteServer(hashId: String) {
        deleted += hashId
        servers.remove(hashId)
    }
    override suspend fun onFollowChanged(hashId: String, following: Boolean) = Unit
    override val committedFollows = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override suspend fun clearAll() = Unit
}
