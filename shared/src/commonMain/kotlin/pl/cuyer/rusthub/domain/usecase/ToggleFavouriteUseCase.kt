package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.FavouriteSyncOperation
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.SyncState
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.util.SyncScheduler

class ToggleFavouriteUseCase(
    private val serverDataSource: ServerDataSource,
    private val cacheDataSource: ServerQueryCacheDataSource,
    private val repository: FavouriteRepository,
    private val syncDataSource: FavouriteSyncDataSource,
    private val scheduler: SyncScheduler
) {
    operator fun invoke(serverId: Long, add: Boolean): Flow<ToggleActionResult> = channelFlow {
        val flow =
            if (add) repository.addFavourite(serverId) else repository.removeFavourite(serverId)

        flow.collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    serverDataSource.updateFavourite(serverId, add)
                    if (add) {
                        cacheDataSource.addServerToCachesWithFilter(
                            serverId,
                            ServerFilter.FAVOURITES.name
                        )
                    }
                    if (!add) {
                        cacheDataSource.removeServerFromCachesWithFilter(
                            serverId,
                            ServerFilter.FAVOURITES.name
                        )
                    }
                    syncDataSource.deleteOperation(serverId)
                    send(ToggleActionResult.Success)
                }

                is Result.Error -> {
                    when (result.exception) {
                        // ConnectivityException rather than its two former
                        // subclasses: AppCheckUnavailableException joined the
                        // family and must queue for later sync just the same.
                        is ConnectivityException,
                        is ServiceUnavailableException -> {
                            serverDataSource.updateFavourite(serverId, add)
                            if (add) {
                                cacheDataSource.addServerToCachesWithFilter(
                                    serverId,
                                    ServerFilter.FAVOURITES.name
                                )
                            }
                            if (!add) {
                                cacheDataSource.removeServerFromCachesWithFilter(
                                    serverId,
                                    ServerFilter.FAVOURITES.name
                                )
                            }
                            syncDataSource.upsertOperation(
                                FavouriteSyncOperation(
                                    serverId,
                                    add,
                                    SyncState.PENDING
                                )
                            )
                            scheduler.schedule(serverId)
                            send(ToggleActionResult.Queued)
                        }

                        else -> send(ToggleActionResult.Error(result.exception))
                    }
                }
            }
        }
    }
}
