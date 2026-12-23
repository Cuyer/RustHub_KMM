package pl.cuyer.rusthub.data.sync.item

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import database.ItemEntity
import database.ItemRemoteKeyEntity
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * Network-backed paging for the item catalog. Room stays the single source of
 * truth the UI reads; this mediator appends server pages for the active
 * [query] on demand, until [ItemCatalogRefreshCoordinator] has the whole
 * catalog cached and only searches still ask the server.
 *
 * One remote-key row per query remembers where APPEND continues and whether
 * the server said stop. REFRESH never clears the items — a failed or offline
 * refresh must not cost the user their cache — it just re-fetches page 1 and
 * upserts (ids are stable, rows converge).
 */
@OptIn(ExperimentalPagingApi::class)
class ItemsRemoteMediator(
    private val query: ItemQuery,
    private val repository: ItemRepository,
    private val dataSource: ItemDataSource,
) : RemoteMediator<Int, ItemEntity>() {

    override suspend fun initialize(): InitializeAction {
        return if (dataSource.getRemoteKey(query)?.isFresh() == true) {
            InitializeAction.SKIP_INITIAL_REFRESH
        } else {
            InitializeAction.LAUNCH_INITIAL_REFRESH
        }
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, ItemEntity>,
    ): MediatorResult {
        val page = when (loadType) {
            LoadType.REFRESH -> 1
            // The list only grows downward; upward from page 1 there is nothing.
            LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
            LoadType.APPEND -> {
                val key = dataSource.getRemoteKey(query)
                    ?: return MediatorResult.Success(endOfPaginationReached = false)
                if (key.end_reached) return MediatorResult.Success(endOfPaginationReached = true)
                key.next_page ?: return MediatorResult.Success(endOfPaginationReached = true)
            }
        }

        val size = if (loadType == LoadType.REFRESH) {
            state.config.initialLoadSize
        } else {
            state.config.pageSize
        }

        val result = repository.getItems(
            page = page,
            size = size,
            category = query.category,
            language = query.language,
            searchQuery = query.search?.takeIf { it.isNotBlank() },
        ).first()

        return when (result) {
            is Result.Success -> {
                val response = result.data
                val endReached = response.page >= response.totalPages || response.items.isEmpty()
                dataSource.savePage(
                    query = query,
                    items = response.items,
                    nextPage = if (endReached) null else response.page + 1,
                    isFirstPage = loadType == LoadType.REFRESH,
                )
                MediatorResult.Success(endOfPaginationReached = endReached)
            }

            is Result.Error -> MediatorResult.Error(result.exception)
        }
    }
}

/** A day, the freshness window of the whole item cache. */
internal fun ItemRemoteKeyEntity.isFresh(): Boolean {
    val age = runCatching { Clock.System.now() - Instant.parse(updated_at) }.getOrNull()
    return age != null && age < 24.hours
}
