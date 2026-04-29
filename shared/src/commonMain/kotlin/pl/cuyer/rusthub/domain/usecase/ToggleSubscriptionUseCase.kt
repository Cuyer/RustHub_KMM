package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.SubscriptionSyncOperation
import pl.cuyer.rusthub.domain.model.SyncState
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.util.SubscriptionSyncScheduler

class ToggleSubscriptionUseCase(
    private val repository: SubscriptionRepository,
    private val syncDataSource: SubscriptionSyncDataSource,
    private val scheduler: SubscriptionSyncScheduler,
    private val refreshServerUseCase: RefreshServerUseCase
) {
    operator fun invoke(serverId: Long, add: Boolean): Flow<ToggleActionResult> = channelFlow {
        val flow =
            if (add) {
                repository.addSubscription(serverId)
            } else {
                repository.removeSubscription(serverId)
            }

        flow.collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    when (val refreshResult = refreshServerUseCase(
                        serverId,
                        filterToRemove = if (!add) ServerFilter.SUBSCRIBED else null
                    )) {
                        is Result.Success -> {
                            syncDataSource.deleteOperation(serverId)
                            send(ToggleActionResult.Success)
                        }
                        is Result.Error -> send(ToggleActionResult.Error(refreshResult.exception))
                    }
                }

                is Result.Error -> {
                    when (result.exception) {
                        is NetworkUnavailableException, is TimeoutException,
                        is ServiceUnavailableException -> {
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
