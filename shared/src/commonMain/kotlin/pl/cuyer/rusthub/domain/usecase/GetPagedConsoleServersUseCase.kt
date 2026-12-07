package pl.cuyer.rusthub.domain.usecase

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.data.local.payload.toDomain
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.console.ConsoleRemoteMediator
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import kotlin.time.Clock

/**
 * The console list, offline-first like PC's: Room serves the rows and a [ConsoleRemoteMediator]
 * keeps the cached query in step with `/console/servers`. Pages dedupe by hashId as they land,
 * so a server the hourly fetch shifts between pages never shows twice.
 */
class GetPagedConsoleServersUseCase(
    private val cache: ConsoleServerCacheDataSource,
    private val coordinator: ConsoleQuerySyncCoordinator,
) {
    @OptIn(ExperimentalPagingApi::class)
    operator fun invoke(query: ConsoleQuery): Flow<PagingData<ConsoleServer>> {
        val cacheKey = query.toCacheKey()
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                // One network page per load, as on the PC list.
                initialLoadSize = PAGE_SIZE,
                prefetchDistance = PAGE_SIZE * 2,
                maxSize = PAGE_SIZE * 8,
                enablePlaceholders = true,
            ),
            remoteMediator = ConsoleRemoteMediator(query, cache, coordinator),
            pagingSourceFactory = { cache.pagingSource(cacheKey) },
        ).flow.map { pagingData ->
            val now = Clock.System.now()
            pagingData.map { it.toDomain(now) }
        }
    }

    private companion object {
        // Must stay in sync with CONSOLE_PAGE_SIZE in ConsoleQuerySyncCoordinatorImpl.
        const val PAGE_SIZE = 25
    }
}
