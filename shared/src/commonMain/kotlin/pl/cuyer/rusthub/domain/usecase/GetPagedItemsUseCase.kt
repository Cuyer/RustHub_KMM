package pl.cuyer.rusthub.domain.usecase

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.data.local.mapper.toItemSummary
import pl.cuyer.rusthub.data.sync.item.ItemsRemoteMediator
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource

/**
 * Paged item catalog: Room is what the UI reads, so browsing and search work
 * offline over whatever is cached, while an [ItemsRemoteMediator] appends
 * server pages for the active query/category/language on demand.
 *
 * Polish is normalized to English because the API has no Polish catalog.
 */
class GetPagedItemsUseCase(
    private val dataSource: ItemDataSource,
    private val repository: ItemRepository,
) {
    @OptIn(ExperimentalPagingApi::class)
    operator fun invoke(
        query: String?,
        category: ItemCategory?,
        language: Language,
    ): Flow<PagingData<ItemSummary>> {
        val itemQuery = ItemQuery(
            language = if (language == Language.POLISH) Language.ENGLISH else language,
            category = category,
            search = query,
        )
        val pager = Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                enablePlaceholders = false,
            ),
            remoteMediator = ItemsRemoteMediator(
                query = itemQuery,
                repository = repository,
                dataSource = dataSource,
            ),
            pagingSourceFactory = {
                dataSource.getItemsPagingSource(itemQuery)
            },
        )
        return pager.flow.map { pagingData -> pagingData.map { it.toItemSummary() } }
    }

    private companion object {
        /**
         * One request per screenful-ish; capped server-side at 100. Kept equal
         * to initialLoadSize so REFRESH and APPEND address the same 1-based
         * server pages without offset math.
         */
        const val PAGE_SIZE = 50
    }
}
