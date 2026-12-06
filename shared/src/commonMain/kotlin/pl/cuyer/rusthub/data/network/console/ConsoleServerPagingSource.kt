package pl.cuyer.rusthub.data.network.console

import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

/**
 * Pages `/console/servers` straight from the network. Unlike the PC list there is
 * no Room cache: the source changes hourly, carries no live state worth showing
 * offline, and the whole set is a few thousand rows.
 */
class ConsoleServerPagingSource(
    private val repository: ConsoleServerRepository,
    private val query: ConsoleQuery,
    private val pageSize: Int,
) : PagingSource<Int, ConsoleServer>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ConsoleServer> {
        val page = params.key ?: 0
        return when (val result = repository.getConsoleServers(page, pageSize, query).first()) {
            is Result.Success -> LoadResult.Page(
                data = result.data.servers,
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (page + 1 < result.data.totalPages) page + 1 else null,
            )
            is Result.Error -> LoadResult.Error(result.exception)
        }
    }

    /** A refresh starts from the top: the list is re-sorted server-side every hour anyway. */
    override fun getRefreshKey(state: PagingState<Int, ConsoleServer>): Int? = null
}
