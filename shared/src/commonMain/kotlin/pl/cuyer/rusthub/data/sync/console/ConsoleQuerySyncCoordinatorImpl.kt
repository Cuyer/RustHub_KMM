package pl.cuyer.rusthub.data.sync.console

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.sync.server.isRecoverableSyncFailure
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.isFresh
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncResult
import pl.cuyer.rusthub.util.KeyedSingleFlightRunner
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Must stay in sync with the page size in [pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase]. */
internal const val CONSOLE_PAGE_SIZE = 25

/** Console twin of [pl.cuyer.rusthub.data.sync.server.ServerQuerySyncCoordinatorImpl]. */
class ConsoleQuerySyncCoordinatorImpl(
    private val repository: ConsoleServerRepository,
    private val cacheDataSource: ConsoleServerCacheDataSource,
) : ConsoleQuerySyncCoordinator {
    private val runner = KeyedSingleFlightRunner<ServerQuerySyncResult>()

    // Delegates to the cache, which persists the API-reported total_items per
    // cache key (survives restart / offline). Emits null until the first fetch.
    override fun observeResultCount(cacheKey: String): Flow<Int?> =
        cacheDataSource.observeResultCount(cacheKey)

    override suspend fun refresh(query: ConsoleQuery, force: Boolean): ServerQuerySyncResult {
        val cacheKey = query.toCacheKey()
        return runner.run("refresh:$cacheKey") {
            val metadata = cacheDataSource.getMetadata(cacheKey)
            val hasResults = cacheDataSource.getActiveResultCount(cacheKey) > 0L
            val now = Clock.System.now()

            if (!force && metadata != null && hasResults && metadata.isFresh(5.minutes, now)) {
                return@run ServerQuerySyncResult(endReached = metadata.endReached)
            }

            when (val result = repository.getConsoleServers(
                page = 0,
                size = CONSOLE_PAGE_SIZE,
                query = query,
            ).first()) {
                is Result.Success -> {
                    cacheDataSource.replaceResults(
                        cacheKey = cacheKey,
                        servers = result.data.servers,
                        totalPages = result.data.totalPages,
                        totalItems = result.data.totalItems,
                        syncedAt = now,
                    )
                    ServerQuerySyncResult(endReached = result.data.totalPages <= 1)
                }

                is Result.Error -> {
                    cacheDataSource.markFailed(cacheKey)
                    // Swallowing the failure is only a kindness when there is
                    // cached data to fall back on. With an empty cache it
                    // reports Success(endOfPaginationReached = true) to Paging,
                    // which renders as a silent "no servers found" — the user
                    // is told the query has no results when in fact the request
                    // never completed. Surface it instead so Paging shows the
                    // error state and its retry.
                    if (!force && hasResults && result.exception.isRecoverableSyncFailure()) {
                        ServerQuerySyncResult(endReached = metadata?.endReached ?: true)
                    } else {
                        throw result.exception
                    }
                }
            }
        }
    }

    override suspend fun append(query: ConsoleQuery): ServerQuerySyncResult {
        val cacheKey = query.toCacheKey()
        return runner.run("append:$cacheKey") {
            val metadata = cacheDataSource.getMetadata(cacheKey)
                ?: return@run refresh(query, force = false)
            if (metadata.endReached) {
                return@run ServerQuerySyncResult(endReached = true)
            }

            val page = metadata.nextPage.coerceAtLeast(1)
            val now = Clock.System.now()

            when (val result = repository.getConsoleServers(
                page = page,
                size = CONSOLE_PAGE_SIZE,
                query = query,
            ).first()) {
                is Result.Success -> {
                    cacheDataSource.appendResults(
                        cacheKey = cacheKey,
                        page = page,
                        servers = result.data.servers,
                        totalPages = result.data.totalPages,
                        totalItems = result.data.totalItems,
                        syncedAt = now,
                    )
                    ServerQuerySyncResult(endReached = page >= result.data.totalPages - 1)
                }

                is Result.Error -> {
                    cacheDataSource.markFailed(cacheKey)
                    // A failure never means endReached. That is Paging's signal
                    // that the query is exhausted and it is sticky for the whole
                    // generation, so treating a transient timeout as "no more
                    // pages" stopped pagination for good — the user scrolled to
                    // the bottom and got nothing, with no error and no retry.
                    // Throwing surfaces MediatorResult.Error instead, which the
                    // footer renders with a retry. Recoverable or not makes no
                    // difference here: both were the wrong answer.
                    throw result.exception
                }
            }
        }
    }
}
