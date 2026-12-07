package pl.cuyer.rusthub.domain.repository.console

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncResult

/** Keeps the console list cache in step with `/console/servers`, as PC's coordinator does. */
interface ConsoleQuerySyncCoordinator {
    /** Total servers matching the key as the backend reported it; null until known. */
    fun observeResultCount(cacheKey: String): Flow<Int?>

    suspend fun refresh(query: ConsoleQuery, force: Boolean): ServerQuerySyncResult

    suspend fun append(query: ConsoleQuery): ServerQuerySyncResult
}
