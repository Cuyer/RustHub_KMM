package pl.cuyer.rusthub.domain.repository.server

import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQueryCacheMetadata

interface ServerQueryCacheDataSource {
    suspend fun getMetadata(cacheKey: String): ServerQueryCacheMetadata?
    suspend fun getActiveResultCount(cacheKey: String): Long
    fun observeResultCount(cacheKey: String): Flow<Int?>
    suspend fun markFailed(cacheKey: String)
    suspend fun replaceResults(
        cacheKey: String,
        servers: List<ServerInfo>,
        pageSize: Int,
        totalPages: Int,
        totalItems: Int,
        syncedAt: Instant,
        updateMetadataWhenUnchanged: Boolean = true
    )
    suspend fun appendResults(
        cacheKey: String,
        page: Int,
        servers: List<ServerInfo>,
        pageSize: Int,
        totalPages: Int,
        totalItems: Int,
        syncedAt: Instant
    )
    suspend fun clearAll()
    suspend fun removeServerFromCachesWithFilter(serverId: Long, filterName: String)
    suspend fun addServerToCachesWithFilter(serverId: Long, filterName: String)
}
