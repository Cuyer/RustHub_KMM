package pl.cuyer.rusthub.data.network.console

import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Instant

class ConsoleServerPagingSourceTest {
    private class FakeRepository(private val totalPages: Int, private val failure: Throwable? = null) :
        ConsoleServerRepository {
        val calls = mutableListOf<Triple<Int, Int, ConsoleQuery>>()

        override fun getConsoleServers(page: Int, size: Int, query: ConsoleQuery): Flow<Result<PagedConsoleServers>> {
            calls += Triple(page, size, query)
            if (failure != null) return flowOf(Result.Error(failure))
            val servers = listOf(ConsoleServer(hashId = "p$page", name = "Server $page", platform = ConsolePlatform.CROSSPLAY))
            return flowOf(Result.Success(PagedConsoleServers(servers = servers, totalPages = totalPages)))
        }

        override fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>> = error("unused")
        override fun getConsoleTabs(): Flow<Result<ConsoleTabs>> = error("unused")
        override fun addConsoleFavourite(hashId: String): Flow<Result<Unit>> = error("unused")
        override fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>> = error("unused")
    }

    /** Serves fixed hashIds per page, as offset paging does when the hourly fetch shifts rows between loads. */
    private class ShiftingRepository(private val pages: Map<Int, List<String>>) : ConsoleServerRepository {
        override fun getConsoleServers(page: Int, size: Int, query: ConsoleQuery): Flow<Result<PagedConsoleServers>> {
            val servers = pages.getValue(page).map {
                ConsoleServer(
                    hashId = it,
                    name = it,
                    platform = ConsolePlatform.PSN,
                    isFavorite = true,
                    lastWipeAt = Instant.parse("2026-12-06T10:00:00Z"),
                )
            }
            return flowOf(Result.Success(PagedConsoleServers(servers = servers, totalPages = pages.size)))
        }

        override fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>> = error("unused")
        override fun getConsoleTabs(): Flow<Result<ConsoleTabs>> = error("unused")
        override fun addConsoleFavourite(hashId: String): Flow<Result<Unit>> = error("unused")
        override fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>> = error("unused")
    }

    private val query = ConsoleQuery(name = "official", platform = ConsolePlatform.PSN)

    private fun PagingSource.LoadResult<Int, ConsoleServer>.ids() =
        assertIs<PagingSource.LoadResult.Page<Int, ConsoleServer>>(this).data.map { it.hashId }

    @Test
    fun appendDropsAServerAnEarlierPageAlreadyShowed() = runBlocking {
        // A server inserted before page 0's end between the two loads pushes "b" onto page 1 too;
        // shown twice, it would reuse a LazyColumn key and crash the list.
        val source = ConsoleServerPagingSource(
            ShiftingRepository(mapOf(0 to listOf("a", "b"), 1 to listOf("b", "c"))), query, pageSize = 2,
        )
        assertEquals(listOf("a", "b"), source.load(PagingSource.LoadParams.Refresh(null, 2, false)).ids())
        assertEquals(listOf("c"), source.load(PagingSource.LoadParams.Append(1, 2, false)).ids())
    }

    @Test
    fun reloadingADroppedPageKeepsItsOwnServers() = runBlocking {
        // maxSize drops page 0 while scrolling down; the prepend that reloads it must not
        // filter its rows against its own earlier load.
        val source = ConsoleServerPagingSource(
            ShiftingRepository(mapOf(0 to listOf("a", "b"), 1 to listOf("b", "c"))), query, pageSize = 2,
        )
        source.load(PagingSource.LoadParams.Refresh(null, 2, false))
        source.load(PagingSource.LoadParams.Append(1, 2, false))
        assertEquals(listOf("a", "b"), source.load(PagingSource.LoadParams.Prepend(0, 2, false)).ids())
    }

    @Test
    fun sendsTheQueryAndAdvancesPageUntilTotalPages() = runBlocking {
        val repository = FakeRepository(totalPages = 2)
        val source = ConsoleServerPagingSource(repository, query, pageSize = 25)

        val first = source.load(PagingSource.LoadParams.Refresh(key = null, loadSize = 25, placeholdersEnabled = false))
        val firstPage = assertIs<PagingSource.LoadResult.Page<Int, ConsoleServer>>(first)
        assertEquals(listOf("p0"), firstPage.data.map { it.hashId })
        assertNull(firstPage.prevKey)
        assertEquals(1, firstPage.nextKey)

        val second = source.load(PagingSource.LoadParams.Append(key = 1, loadSize = 25, placeholdersEnabled = false))
        val secondPage = assertIs<PagingSource.LoadResult.Page<Int, ConsoleServer>>(second)
        assertEquals(0, secondPage.prevKey)
        assertNull(secondPage.nextKey, "page 1 of 2 is the last")

        assertEquals(listOf(Triple(0, 25, query), Triple(1, 25, query)), repository.calls)
    }

    @Test
    fun emptyResultHasNoNextPage() = runBlocking {
        val source = ConsoleServerPagingSource(FakeRepository(totalPages = 0), query, pageSize = 25)
        val page = source.load(PagingSource.LoadParams.Refresh(null, 25, false))
        assertNull(assertIs<PagingSource.LoadResult.Page<Int, ConsoleServer>>(page).nextKey)
    }

    @Test
    fun surfacesNetworkErrorAsLoadResultError() = runBlocking {
        val failure = IllegalStateException("offline")
        val source = ConsoleServerPagingSource(FakeRepository(totalPages = 2, failure = failure), query, pageSize = 25)
        val result = source.load(PagingSource.LoadParams.Refresh(null, 25, false))
        assertSame(failure, assertIs<PagingSource.LoadResult.Error<Int, ConsoleServer>>(result).throwable)
    }
}
