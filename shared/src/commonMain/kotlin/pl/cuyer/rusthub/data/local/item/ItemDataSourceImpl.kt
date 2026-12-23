package pl.cuyer.rusthub.data.local.item

import androidx.paging.PagingSource
import database.ItemEntity
import database.ItemRemoteKeyEntity
import database.ItemSearchHitEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

class ItemDataSourceImpl(
    db: RustHubDatabase,
) : ItemDataSource, Queries(db) {
    private val itemDao = db.itemDao()

    override suspend fun getRemoteKey(query: ItemQuery): ItemRemoteKeyEntity? {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(null) { itemDao.getRemoteKey(query.cacheKey) }
        }
    }

    override suspend fun savePage(
        query: ItemQuery,
        items: List<ItemSummary>,
        nextPage: Int?,
        isFirstPage: Boolean,
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    itemDao.upsert(items.map { it.toEntity(query.language) })
                    if (query.tokens.isNotEmpty()) {
                        if (isFirstPage) itemDao.clearSearchHits(query.cacheKey)
                        itemDao.upsertSearchHits(
                            items.map { ItemSearchHitEntity(query.cacheKey, it.id) }
                        )
                    }
                    itemDao.upsertRemoteKey(remoteKey(query, nextPage))
                }
            }
        }
    }

    override suspend fun replaceCatalog(items: List<ItemSummary>, language: Language) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    itemDao.clearItems(language.toEntity())
                    itemDao.insert(items.map { it.toEntity(language) })
                    (listOf(null) + ItemCategory.entries).forEach { category ->
                        itemDao.upsertRemoteKey(
                            remoteKey(ItemQuery(language, category), nextPage = null)
                        )
                    }
                    // Searches pile up otherwise; one this old would be fetched again anyway.
                    itemDao.deleteRemoteKeysOlderThan((Clock.System.now() - 24.hours).toString())
                    itemDao.deleteOrphanedSearchHits()
                }
            }
        }
    }

    override fun getItemsPagingSource(query: ItemQuery): PagingSource<Int, ItemEntity> {
        return itemDao.findPagedFiltered(
            tokensJson = Json.encodeToString(query.tokens),
            queryKey = query.cacheKey,
            category = query.category?.name,
            language = query.language.toEntity(),
        )
    }
}

private fun remoteKey(query: ItemQuery, nextPage: Int?) = ItemRemoteKeyEntity(
    query_key = query.cacheKey,
    next_page = nextPage,
    end_reached = nextPage == null,
    updated_at = Clock.System.now().toString(),
)

private fun ItemSummary.toEntity(language: Language): ItemEntity {
    return ItemEntity(
        id = id,
        name = name,
        short_name = shortName,
        image = image,
        categories = categories.joinToString(",") { it.name },
        language = language.toEntity(),
        description = description,
        search_text = "${name.orEmpty()} ${shortName.orEmpty()}".lowercase(),
    )
}

private fun Language.toEntity(): LanguageEntity = LanguageEntity.valueOf(name)
