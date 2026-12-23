package pl.cuyer.rusthub.domain.repository.item.local

import androidx.paging.PagingSource
import database.ItemEntity
import database.ItemRemoteKeyEntity
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language

interface ItemDataSource {
    suspend fun getRemoteKey(query: ItemQuery): ItemRemoteKeyEntity?

    /**
     * Stores one server page of [query] and where the next one starts; a null [nextPage] is the
     * end. [isFirstPage] forgets which items the server had returned for this search before.
     */
    suspend fun savePage(
        query: ItemQuery,
        items: List<ItemSummary>,
        nextPage: Int?,
        isFirstPage: Boolean,
    )

    /**
     * Replaces everything cached in [language] with the whole catalog, which also completes the
     * pagination of every list that is not a search.
     */
    suspend fun replaceCatalog(items: List<ItemSummary>, language: Language)

    fun getItemsPagingSource(query: ItemQuery): PagingSource<Int, ItemEntity>
}
