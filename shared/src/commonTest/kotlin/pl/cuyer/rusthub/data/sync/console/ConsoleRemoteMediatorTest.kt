package pl.cuyer.rusthub.data.sync.console

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import database.ConsoleServerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.console.ConsoleRemoteMediator
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalPagingApi::class)
class ConsoleRemoteMediatorTest {
    private val query = ConsoleQuery()
    private val key = query.toCacheKey()
    private val cache = FakeConsoleServerCache()
    private val coordinator = FakeCoordinator()
    private val mediator = ConsoleRemoteMediator(query, cache, coordinator)

    @Test
    fun initializeSkipsRefreshWhenCacheIsFreshWithRows() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.minutes)

        assertEquals(RemoteMediator.InitializeAction.SKIP_INITIAL_REFRESH, mediator.initialize())
    }

    @Test
    fun initializeLaunchesRefreshOtherwise() = runBlocking {
        assertEquals(RemoteMediator.InitializeAction.LAUNCH_INITIAL_REFRESH, mediator.initialize())

        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.hours)
        assertEquals(RemoteMediator.InitializeAction.LAUNCH_INITIAL_REFRESH, mediator.initialize())

        cache.seed(key, rows = 0, lastSuccessAt = Clock.System.now() - 1.minutes)
        assertEquals(RemoteMediator.InitializeAction.LAUNCH_INITIAL_REFRESH, mediator.initialize())
    }

    @Test
    fun refreshErrorBecomesMediatorResultError() = runBlocking {
        // A timeout, which the crash reporter skips; a reported one would need Firebase here.
        val failure = TimeoutException("timed out")
        coordinator.refreshError = failure

        val result = mediator.load(LoadType.REFRESH, emptyState())

        assertSame(failure, assertIs<RemoteMediator.MediatorResult.Error>(result).throwable)
        assertEquals(listOf(false), coordinator.refreshForces)
    }

    @Test
    fun appendReportsTheCoordinatorsEnd() = runBlocking {
        coordinator.appendResult = ServerQuerySyncResult(endReached = true)

        val result = mediator.load(LoadType.APPEND, emptyState())

        assertTrue(assertIs<RemoteMediator.MediatorResult.Success>(result).endOfPaginationReached)
    }

    @Test
    fun prependEndsAtOnce() = runBlocking {
        val result = mediator.load(LoadType.PREPEND, emptyState())

        assertTrue(assertIs<RemoteMediator.MediatorResult.Success>(result).endOfPaginationReached)
        assertEquals(emptyList(), coordinator.refreshForces)
    }

    private fun emptyState() = PagingState<Int, ConsoleServerEntity>(
        pages = emptyList(),
        anchorPosition = null,
        config = PagingConfig(pageSize = 25, initialLoadSize = 25),
        leadingPlaceholderCount = 0,
    )

    private class FakeCoordinator : ConsoleQuerySyncCoordinator {
        val refreshForces = mutableListOf<Boolean>()
        var refreshError: Throwable? = null
        var appendResult = ServerQuerySyncResult(endReached = false)

        override fun observeResultCount(cacheKey: String): Flow<Int?> = flowOf(null)

        override suspend fun refresh(query: ConsoleQuery, force: Boolean): ServerQuerySyncResult {
            refreshForces += force
            refreshError?.let { throw it }
            return ServerQuerySyncResult(endReached = false)
        }

        override suspend fun append(query: ConsoleQuery): ServerQuerySyncResult = appendResult
    }
}
