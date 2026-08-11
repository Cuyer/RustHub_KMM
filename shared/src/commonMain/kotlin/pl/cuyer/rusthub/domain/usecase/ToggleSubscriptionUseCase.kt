package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.SubscriptionSyncOperation
import pl.cuyer.rusthub.domain.model.SyncState
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.util.SubscriptionSyncScheduler

class ToggleSubscriptionUseCase(
    private val serverDataSource: ServerDataSource,
    private val cacheDataSource: ServerQueryCacheDataSource,
    private val repository: SubscriptionRepository,
    private val syncDataSource: SubscriptionSyncDataSource,
    private val scheduler: SubscriptionSyncScheduler
) {
    operator fun invoke(serverId: Long, add: Boolean): Flow<ToggleActionResult> = channelFlow {
        val flow =
            if (add) repository.addSubscription(serverId) else repository.removeSubscription(serverId)

        flow.collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    serverDataSource.updateSubscription(serverId, add)
                    if (add) {
                        cacheDataSource.addServerToCachesWithFilter(
                            serverId,
                            ServerFilter.SUBSCRIBED.name
                        )
                    }
                    if (!add) {
                        cacheDataSource.removeServerFromCachesWithFilter(
                            serverId,
                            ServerFilter.SUBSCRIBED.name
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
                            serverDataSource.updateSubscription(serverId, add)
                            if (add) {
                                cacheDataSource.addServerToCachesWithFilter(
                                    serverId,
                                    ServerFilter.SUBSCRIBED.name
                                )
                            }
                            if (!add) {
                                cacheDataSource.removeServerFromCachesWithFilter(
                                    serverId,
                                    ServerFilter.SUBSCRIBED.name
                                )
                            }
                            syncDataSource.upsertOperation(
                                SubscriptionSyncOperation(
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
