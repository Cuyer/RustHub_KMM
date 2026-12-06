package pl.cuyer.rusthub.data.network.console

import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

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
    }

    private val query = ConsoleQuery(name = "official", platform = ConsolePlatform.PSN)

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
