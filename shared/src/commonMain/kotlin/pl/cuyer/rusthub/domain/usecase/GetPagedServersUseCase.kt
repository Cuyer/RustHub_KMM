package pl.cuyer.rusthub.domain.usecase

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.data.local.mapper.toServerInfo
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.resolvePresets
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.server.ServerRemoteMediator

class GetPagedServersUseCase(
    private val dataSource: ServerDataSource,
    private val cacheDataSource: ServerQueryCacheDataSource,
    private val syncCoordinator: ServerQuerySyncCoordinator
) {
    @OptIn(ExperimentalPagingApi::class)
    operator fun invoke(
        searchQuery: String?,
        filters: ServerQuery,
    ): Flow<PagingData<ServerInfo>> {
        // Expand client-side presets (e.g. WIPING_SOON) before anything else,
        // so the cache key matches what is actually requested.
        val resolved = filters.resolvePresets()
        val cacheKey = resolved.toCacheKey(searchQuery)
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                // Match the API page size so the very first fetch returns exactly one
                // network page — without this the default initialLoadSize (3 * pageSize)
                // forces Paging to immediately trigger 2 chained APPENDs on cold start.
                initialLoadSize = PAGE_SIZE,
                // Pull the next page slightly earlier so the upsert transaction has time
                // to land before the user reaches the bottom of the buffer.
                prefetchDistance = PAGE_SIZE * 2,
                // Cap the in-memory window. Without this the Paging library never drops
                // pages — RAM grows linearly with scroll depth and so does the cost of
                // every PagingData diff.
                maxSize = PAGE_SIZE * 8,
                enablePlaceholders = true,
            ),
            remoteMediator = ServerRemoteMediator(
                cacheKey,
                cacheDataSource,
                syncCoordinator,
                resolved,
                searchQuery,
            ),
            pagingSourceFactory = {
                dataSource.getServersPagingSource(
                    cacheKey,
                )
            },
        ).flow.map { pagingData ->
            pagingData.map { it.toServerInfo() }
        }
    }

    private companion object {
        // Must stay in sync with SERVER_PAGE_SIZE in ServerQuerySyncCoordinatorImpl.
        const val PAGE_SIZE = 25
    }
}
