package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Sends the follow bookmarks [pl.cuyer.rusthub.domain.usecase.ToggleFavouriteUseCase]
 * queued because the request could not go through.
 */
class FavouriteSyncWork(
    private val repository: FavouriteRepository,
    private val syncDataSource: FavouriteSyncDataSource,
    private val serverDataSource: ServerDataSource,
    private val cacheDataSource: ServerQueryCacheDataSource,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult = coroutineScope {
        val operations = syncDataSource.getPendingOperations()
        if (operations.isEmpty()) return@coroutineScope BackgroundWorkResult.SUCCESS

        val tasks = operations.map { operation ->
            async {
                var success = false
                var throwable: Throwable? = null
                repository.run {
                    if (operation.isAdd) addFavourite(operation.serverId)
                    else removeFavourite(operation.serverId)
                }.collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            serverDataSource.updateFavourite(operation.serverId, operation.isAdd)
                            if (!operation.isAdd) {
                                cacheDataSource.removeServerFromCachesWithFilter(
                                    operation.serverId,
                                    ServerFilter.FAVOURITES.name
                                )
                            }
                            syncDataSource.deleteOperation(operation.serverId)
                            success = true
                        }

                        is Result.Error -> {
                            when (result.exception) {
                                is FavoriteLimitException -> {
                                    syncDataSource.deleteOperation(operation.serverId)
                                    success = true
                                }
                                else -> {
                                    throwable = result.exception
                                    success = false
                                }
                            }
                        }
                    }
                }
                if (success) null else Pair(operation, throwable)
            }
        }

        val results = tasks.awaitAll().filterNotNull()
        return@coroutineScope if (results.isNotEmpty()) {
            results.forEach { (_, throwable) ->
                CrashReporter.recordException(Exception(throwable))
            }
            BackgroundWorkResult.RETRY
        } else BackgroundWorkResult.SUCCESS
    }

    override suspend fun hasPendingWork(): Boolean =
        syncDataSource.getPendingOperations().isNotEmpty()
}
