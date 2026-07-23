package pl.cuyer.rusthub.domain.repository.server

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ServerQuery

data class ServerQuerySyncResult(
    val endReached: Boolean
)

interface ServerQuerySyncCoordinator {
    suspend fun refresh(
        cacheKey: String,
        filters: ServerQuery,
        searchQuery: String?,
        force: Boolean = false
    ): ServerQuerySyncResult

    suspend fun append(
        cacheKey: String,
        filters: ServerQuery,
        searchQuery: String?
    ): ServerQuerySyncResult

    /**
     * Total number of servers matching [cacheKey] as reported by the API
     * (`total_items`). Emits `null` until the first successful fetch for that
     * query. Kept in memory only — resets on process death.
     */
    fun observeResultCount(cacheKey: String): Flow<Int?>
}
