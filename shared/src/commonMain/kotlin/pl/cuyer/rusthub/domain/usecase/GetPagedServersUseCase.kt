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
        val cacheKey = filters.toCacheKey(searchQuery)
        return Pager(
            config = PagingConfig(
                pageSize = 25,
                enablePlaceholders = true,
            ),
            remoteMediator = ServerRemoteMediator(
                cacheKey,
                cacheDataSource,
                syncCoordinator,
                filters,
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
}
