package pl.cuyer.rusthub.domain.repository.console

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import database.ConsoleServerEntity
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.isFresh
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.util.recordIfWorthReporting
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Console twin of [pl.cuyer.rusthub.domain.repository.server.ServerRemoteMediator]. */
@OptIn(ExperimentalPagingApi::class)
class ConsoleRemoteMediator(
    private val query: ConsoleQuery,
    private val cache: ConsoleServerCacheDataSource,
    private val coordinator: ConsoleQuerySyncCoordinator,
) : RemoteMediator<Int, ConsoleServerEntity>() {
    private val cacheKey = query.toCacheKey()

    override suspend fun initialize(): InitializeAction {
        val metadata = cache.getMetadata(cacheKey)
        val hasResults = cache.getActiveResultCount(cacheKey) > 0L
        return if (metadata != null && hasResults && metadata.isFresh(5.minutes, Clock.System.now())) {
            InitializeAction.SKIP_INITIAL_REFRESH
        } else {
            InitializeAction.LAUNCH_INITIAL_REFRESH
        }
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, ConsoleServerEntity>,
    ): MediatorResult {
        return try {
            when (loadType) {
                LoadType.REFRESH -> MediatorResult.Success(
                    endOfPaginationReached = coordinator.refresh(query, force = false).endReached
                )
                LoadType.PREPEND -> MediatorResult.Success(endOfPaginationReached = true)
                LoadType.APPEND -> MediatorResult.Success(
                    endOfPaginationReached = coordinator.append(query).endReached
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.recordIfWorthReporting()
            MediatorResult.Error(e)
        }
    }
}
