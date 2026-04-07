package pl.cuyer.rusthub.domain.repository.server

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
}
