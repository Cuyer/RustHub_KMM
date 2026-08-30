package pl.cuyer.rusthub.domain.repository.server

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import database.ServerEntity
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.domain.model.isFresh
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.util.recordIfWorthReporting
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalPagingApi::class, ExperimentalTime::class)
class ServerRemoteMediator(
    private val cacheKey: String,
    private val cacheDataSource: ServerQueryCacheDataSource,
    private val syncCoordinator: ServerQuerySyncCoordinator,
    private val query: ServerQuery,
    private val searchQuery: String?,
) : RemoteMediator<Int, ServerEntity>() {
    override suspend fun initialize(): RemoteMediator.InitializeAction {
        val metadata = cacheDataSource.getMetadata(cacheKey)
        val hasResults = cacheDataSource.getActiveResultCount(cacheKey) > 0L
        return if (metadata != null && hasResults && metadata.isFresh(5.minutes, Clock.System.now())) {
            RemoteMediator.InitializeAction.SKIP_INITIAL_REFRESH
        } else {
            RemoteMediator.InitializeAction.LAUNCH_INITIAL_REFRESH
        }
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, ServerEntity>,
    ): MediatorResult {
        return try {
            when (loadType) {
                LoadType.REFRESH -> {
                    val result = syncCoordinator.refresh(
                        cacheKey = cacheKey,
                        filters = query,
                        searchQuery = searchQuery,
                        force = false
                    )
                    MediatorResult.Success(endOfPaginationReached = result.endReached)
                }
                LoadType.PREPEND -> MediatorResult.Success(endOfPaginationReached = true)
                LoadType.APPEND -> {
                    val result = syncCoordinator.append(
                        cacheKey = cacheKey,
                        filters = query,
                        searchQuery = searchQuery
                    )
                    MediatorResult.Success(endOfPaginationReached = result.endReached)
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.recordIfWorthReporting()
            MediatorResult.Error(e)
        }
    }
}
