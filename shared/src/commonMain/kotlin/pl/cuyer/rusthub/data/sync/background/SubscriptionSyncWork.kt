package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Sends the wipe-alert changes (the second half of a follow)
 * [pl.cuyer.rusthub.domain.usecase.ToggleSubscriptionUseCase] queued because the
 * request could not go through.
 */
class SubscriptionSyncWork(
    private val repository: SubscriptionRepository,
    private val syncDataSource: SubscriptionSyncDataSource,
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
                    if (operation.isAdd) addSubscription(operation.serverId)
                    else removeSubscription(operation.serverId)
                }.collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            serverDataSource.updateSubscription(operation.serverId, operation.isAdd)
                            if (!operation.isAdd) {
                                cacheDataSource.removeServerFromCachesWithFilter(
                                    operation.serverId,
                                    ServerFilter.SUBSCRIBED.name
                                )
                            }
                            syncDataSource.deleteOperation(operation.serverId)
                            success = true
                        }
                        is Result.Error -> {
                            when (result.exception) {
                                is SubscriptionLimitException -> {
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
