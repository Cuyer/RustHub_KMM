package pl.cuyer.rusthub.domain.repository.item.local

import androidx.paging.PagingSource
import database.ItemEntity
import kotlin.time.Instant
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.ItemSyncMetadata
import pl.cuyer.rusthub.domain.model.Language

interface ItemDataSource {
    suspend fun upsertItems(items: List<ItemSummary>, language: Language)
    suspend fun replaceItems(items: List<ItemSummary>, language: Language, syncedAt: Instant)
    suspend fun clearItems()
    suspend fun isEmpty(language: Language): Boolean
    suspend fun getSyncMetadata(language: Language): ItemSyncMetadata?
    suspend fun markSyncing(language: Language)
    suspend fun markFailed(language: Language)
    fun getItemsPagingSource(
        name: String?,
        category: ItemCategory?,
        language: Language,
    ): PagingSource<Int, ItemEntity>
}
