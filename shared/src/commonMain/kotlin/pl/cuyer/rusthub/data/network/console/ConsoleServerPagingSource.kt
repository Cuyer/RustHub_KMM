package pl.cuyer.rusthub.data.network.console

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

/**
 * Pages `/console/servers` straight from the network. Unlike the PC list there is
 * no Room cache: the source changes hourly, carries no live state worth showing
 * offline, and the whole set is a few thousand rows.
 *
 * The endpoint pages by offset, so a row the hourly fetch inserts or renames
 * between two loads can push a server already shown onto the next page. The
 * list keys rows by [ConsoleServer.hashId], and a repeated key crashes it, so
 * each page drops servers another page of this generation already shows.
 */
class ConsoleServerPagingSource(
    private val repository: ConsoleServerRepository,
    private val query: ConsoleQuery,
    private val pageSize: Int,
) : PagingSource<Int, ConsoleServer>() {

    /** hashIds each loaded page shows, by page key; a reloaded page replaces its own entry. */
    private val shownByPage = mutableMapOf<Int, Set<String>>()
    private val shownLock = Mutex()

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ConsoleServer> {
        val page = params.key ?: 0
        return when (val result = repository.getConsoleServers(page, pageSize, query).first()) {
            is Result.Success -> LoadResult.Page(
                data = withoutServersShownElsewhere(page, result.data.servers),
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (page + 1 < result.data.totalPages) page + 1 else null,
            )
            is Result.Error -> LoadResult.Error(result.exception)
        }
    }

    private suspend fun withoutServersShownElsewhere(page: Int, servers: List<ConsoleServer>): List<ConsoleServer> =
        shownLock.withLock {
            val elsewhere = shownByPage.filterKeys { it != page }.values.flatten().toSet()
            val kept = servers.filter { it.hashId !in elsewhere }.distinctBy { it.hashId }
            shownByPage[page] = kept.mapTo(HashSet()) { it.hashId }
            kept
        }

    /** A refresh starts from the top: the list is re-sorted server-side every hour anyway. */
    override fun getRefreshKey(state: PagingState<Int, ConsoleServer>): Int? = null
}
