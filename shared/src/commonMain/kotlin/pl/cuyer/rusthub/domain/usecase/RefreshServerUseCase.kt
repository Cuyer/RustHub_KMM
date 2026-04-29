package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerRepository

class RefreshServerUseCase(
    private val serverRepository: ServerRepository,
    private val serverDataSource: ServerDataSource,
    private val cacheDataSource: ServerQueryCacheDataSource
) {
    suspend operator fun invoke(
        serverId: Long,
        filterToRemove: ServerFilter? = null
    ): Result<Unit> {
        return when (val result = serverRepository.getServer(serverId).first()) {
            is Result.Success -> {
                serverDataSource.upsertServers(listOf(result.data))
                if (filterToRemove != null) {
                    cacheDataSource.removeServerFromCachesWithFilter(serverId, filterToRemove.name)
                }
                Result.Success(Unit)
            }
            is Result.Error -> result
        }
    }
}
