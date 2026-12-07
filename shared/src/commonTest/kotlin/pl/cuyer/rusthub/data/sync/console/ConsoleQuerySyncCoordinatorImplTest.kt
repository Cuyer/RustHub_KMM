package pl.cuyer.rusthub.data.sync.console

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class ConsoleQuerySyncCoordinatorImplTest {
    private val query = ConsoleQuery(name = "rusty")
    private val key = query.toCacheKey()
    private val cache = FakeConsoleServerCache()
    private val repository = FakeRepository()
    private val coordinator = ConsoleQuerySyncCoordinatorImpl(repository, cache)

    @Test
    fun freshCacheWithRowsSkipsTheNetwork() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.minutes, endReached = true)

        val result = coordinator.refresh(query, force = false)

        assertTrue(result.endReached)
        assertEquals(emptyList(), repository.requests)
    }

    @Test
    fun forcedRefreshFetchesPageZeroAndReplacesResults() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.minutes)
        repository.page = PagedConsoleServers(listOf(server("a"), server("b")), totalPages = 3, totalItems = 61)

        val result = coordinator.refresh(query, force = true)

        assertEquals(listOf(Request(page = 0, size = 25, query = query)), repository.requests)
        assertEquals(listOf(FakeConsoleServerCache.Replace(key, listOf("a", "b"), 3, 61)), cache.replaced)
        assertFalse(result.endReached)
    }

    @Test
    fun recoverableFailureWithCachedRowsKeepsTheCache() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.hours, endReached = true)
        repository.error = ConnectivityException("offline")

        val result = coordinator.refresh(query, force = false)

        assertTrue(result.endReached)
        assertEquals(emptyList(), cache.replaced)
        assertEquals(listOf(key), cache.failed)
    }

    @Test
    fun failureOnEmptyCacheThrows() = runBlocking {
        repository.error = ConnectivityException("offline")

        assertFailsWith<ConnectivityException> { coordinator.refresh(query, force = false) }
        Unit
    }

    @Test
    fun unrecoverableFailureThrowsEvenWithCachedRows() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now() - 1.hours)
        repository.error = NotFoundException("gone")

        assertFailsWith<NotFoundException> { coordinator.refresh(query, force = false) }
        Unit
    }

    @Test
    fun appendFetchesTheNextPageAndAppends() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now(), nextPage = 1)
        repository.page = PagedConsoleServers(listOf(server("c")), totalPages = 2, totalItems = 26)

        val result = coordinator.append(query)

        assertEquals(listOf(Request(page = 1, size = 25, query = query)), repository.requests)
        assertEquals(listOf(FakeConsoleServerCache.Append(key, 1, listOf("c"))), cache.appended)
        assertTrue(result.endReached)
    }

    @Test
    fun appendFailureThrowsAndNeverEndsPagination() = runBlocking {
        cache.seed(key, rows = 25, lastSuccessAt = Clock.System.now(), nextPage = 1)
        repository.error = ConnectivityException("offline")

        assertFailsWith<ConnectivityException> { coordinator.append(query) }
        assertEquals(emptyList(), cache.appended)
    }

    @Test
    fun concurrentRefreshesOfOneKeyMakeOneRequest() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate

        val first = async { coordinator.refresh(query, force = true) }
        val second = async { coordinator.refresh(query, force = true) }
        repeat(5) { yield() }
        gate.complete(Unit)
        first.await()
        second.await()

        assertEquals(1, repository.requests.size)
    }

    private data class Request(val page: Int, val size: Int, val query: ConsoleQuery)

    private class FakeRepository : ConsoleServerRepository {
        val requests = mutableListOf<Request>()
        var page = PagedConsoleServers(emptyList(), totalPages = 1, totalItems = 0)
        var error: Throwable? = null
        var gate: CompletableDeferred<Unit>? = null

        override fun getConsoleServers(page: Int, size: Int, query: ConsoleQuery): Flow<Result<PagedConsoleServers>> = flow {
            requests += Request(page, size, query)
            gate?.await()
            emit(error?.let { Result.Error(it) } ?: Result.Success(this@FakeRepository.page))
        }

        override fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>> = throw UnsupportedOperationException()
        override fun getConsoleTabs(): Flow<Result<ConsoleTabs>> = flowOf(Result.Success(ConsoleTabs()))
        override fun addConsoleFavourite(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
        override fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
        override fun recordConsoleJoinIntent(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
    }

    private fun server(hashId: String) = ConsoleServer(hashId = hashId, name = hashId, platform = ConsolePlatform.PSN)
}
