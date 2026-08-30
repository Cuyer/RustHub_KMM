package pl.cuyer.rusthub.data.sync.item

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import database.ItemEntity
import database.ItemRemoteKeyEntity
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Network-backed paging for the item catalog. Room stays the single source of
 * truth the UI reads (so cached pages keep working offline, and offline search
 * runs over whatever slice is cached); this mediator appends server pages for
 * the active (language, category, search) combination on demand instead of
 * the old fetch-the-whole-catalog sync.
 *
 * One remote-key row per normalized query remembers where APPEND continues
 * and whether the server said stop. REFRESH never clears the table — a failed
 * or offline refresh must not cost the user their cache — it just re-fetches
 * page 1 and upserts (ids are stable, rows converge).
 */
@OptIn(ExperimentalPagingApi::class, ExperimentalTime::class)
class ItemsRemoteMediator(
    private val query: String?,
    private val category: ItemCategory?,
    private val language: Language,
    private val repository: ItemRepository,
    private val dataSource: ItemDataSource,
) : RemoteMediator<Int, ItemEntity>() {

    private val queryKey = buildString {
        append(language.name)
        append('|')
        append(category?.name ?: "*")
        append('|')
        append(query?.trim()?.lowercase().orEmpty())
    }

    override suspend fun initialize(): InitializeAction {
        val key = dataSource.getRemoteKey(queryKey) ?: return InitializeAction.LAUNCH_INITIAL_REFRESH
        val age = runCatching { Clock.System.now() - Instant.parse(key.updated_at) }.getOrNull()
        return if (age != null && age < CACHE_FRESHNESS) {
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
                val key = dataSource.getRemoteKey(queryKey)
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
            category = category,
            language = language,
            searchQuery = query?.takeIf { it.isNotBlank() },
        ).first()

        return when (result) {
            is Result.Success -> {
                val response = result.data
                dataSource.upsertItems(response.items, language)
                val endReached = response.page >= response.totalPages || response.items.isEmpty()
                dataSource.upsertRemoteKey(
                    ItemRemoteKeyEntity(
                        query_key = queryKey,
                        next_page = if (endReached) null else response.page + 1,
                        end_reached = endReached,
                        updated_at = Clock.System.now().toString(),
                    )
                )
                MediatorResult.Success(endOfPaginationReached = endReached)
            }

            is Result.Error -> MediatorResult.Error(result.exception)
        }
    }

    private companion object {
        /** Matches the freshness window the old daily catalog sync used. */
        val CACHE_FRESHNESS = 24.hours
    }
}
