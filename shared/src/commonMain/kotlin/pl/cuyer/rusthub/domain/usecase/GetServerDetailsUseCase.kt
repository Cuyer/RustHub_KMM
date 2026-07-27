package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * Streams a server's details from the local cache, filling the cache from the
 * network first when the server has never been browsed.
 *
 * The cache-only path was sufficient while details could only be reached by
 * tapping a row in the already-cached list. Notification deep links can target
 * a server the user has never opened, which would otherwise render an empty
 * screen.
 */
class GetServerDetailsUseCase(
    private val dataSource: ServerDataSource,
    private val repository: ServerRepository,
) {
    operator fun invoke(serverId: Long): Flow<ServerInfo?> = flow {
        if (dataSource.getServerById(serverId).first() == null) {
            fetchIntoCache(serverId)
        }
        emitAll(dataSource.getServerById(serverId))
    }

    /**
     * Best-effort. A failure here (offline, 404, timeout) leaves the cache
     * empty and the caller sees `null`, which is the same outcome as before —
     * the screen's own error handling takes over.
     */
    private suspend fun fetchIntoCache(serverId: Long) {
        runCatching {
            val result = repository.getServer(serverId).first()
            if (result is Result.Success) {
                dataSource.upsertServers(listOf(result.data))
            }
        }.onFailure { it.rethrowIfCancellation() }
    }
}
