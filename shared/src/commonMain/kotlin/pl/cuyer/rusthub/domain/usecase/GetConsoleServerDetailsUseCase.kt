package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

/**
 * A console server's details, cache first: the stored row shows at once (and offline), then the
 * network answer replaces it and refreshes the row. A server the backend no longer lists is
 * dropped from the cache, so cached lists stop showing it too.
 */
class GetConsoleServerDetailsUseCase(
    private val repository: ConsoleServerRepository,
    private val cache: ConsoleServerCacheDataSource,
) {
    operator fun invoke(hashId: String): Flow<Result<ConsoleServer>> = flow {
        cache.getServer(hashId)?.let { emit(Result.Success(it)) }
        repository.getConsoleServer(hashId).collect { result ->
            when (result) {
                is Result.Success -> cache.upsertServer(result.data)
                is Result.Error -> if (result.exception is NotFoundException) cache.deleteServer(hashId)
            }
            emit(result)
        }
    }
}
