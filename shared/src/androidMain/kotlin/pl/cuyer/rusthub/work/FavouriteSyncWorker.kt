package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.usecase.RefreshServerUseCase
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.common.Result as DomainResult

class FavouriteSyncWorker(
    appContext: Context,
    params: WorkerParameters,
    private val repository: FavouriteRepository,
    private val syncDataSource: FavouriteSyncDataSource,
    private val refreshServerUseCase: RefreshServerUseCase
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = coroutineScope {
        val operations = syncDataSource.getPendingOperations()
        if (operations.isEmpty()) return@coroutineScope Result.success()

        val tasks = operations.map { operation ->
            async {
                var success = false
                var throwable: Throwable? = null
                repository.run {
                    if (operation.isAdd) addFavourite(operation.serverId)
                    else removeFavourite(operation.serverId)
                }.collectLatest { result ->
                    when (result) {
                        is DomainResult.Success -> {
                            when (val refreshResult = refreshServerUseCase(
                                operation.serverId,
                                filterToRemove = if (!operation.isAdd) ServerFilter.FAVOURITES else null
                            )) {
                                is DomainResult.Success -> {
                                    syncDataSource.deleteOperation(operation.serverId)
                                    success = true
                                }
                                is DomainResult.Error -> {
                                    throwable = refreshResult.exception
                                    success = false
                                }
                            }
                        }

                        is DomainResult.Error -> {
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
            results.forEach { (operation, throwable) ->
                CrashReporter.recordException(Exception(throwable))
            }
            Result.retry()
        } else Result.success()
    }
}
