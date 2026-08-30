package pl.cuyer.rusthub.data.local.item

import androidx.paging.PagingSource
import database.ItemEntity
import database.ItemRemoteKeyEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource

class ItemDataSourceImpl(
    db: RustHubDatabase,
) : ItemDataSource, Queries(db) {
    private val itemDao = db.itemDao()

    override suspend fun upsertItems(items: List<ItemSummary>, language: Language) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    items.forEach { item ->
                        itemDao.upsert(
                            item.toEntity(language)
                        )
                    }
                }
            }
        }
    }

    override suspend fun getRemoteKey(queryKey: String): ItemRemoteKeyEntity? {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(null) { itemDao.getRemoteKey(queryKey) }
        }
    }

    override suspend fun upsertRemoteKey(key: ItemRemoteKeyEntity) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync { itemDao.upsertRemoteKey(key) }
        }
    }

    override suspend fun clearRemoteKeys() {
        withContext(Dispatchers.IO) {
            safeExecuteAsync { itemDao.clearRemoteKeys() }
        }
    }

    override fun getItemsPagingSource(
        name: String?,
        category: ItemCategory?,
        language: Language,
    ): PagingSource<Int, ItemEntity> {
        val query = name.orEmpty()
        return itemDao.findPagedFiltered(
            name = query,
            category = category?.name,
            language = language.toEntity(),
        )
    }
}

private fun ItemSummary.toEntity(language: Language): ItemEntity {
    return ItemEntity(
        id = id,
        name = name,
        short_name = shortName,
        image = image,
        categories = categories.joinToString(",") { it.name },
        language = language.toEntity(),
        description = description,
    )
}

private fun Language.toEntity(): LanguageEntity = when (this) {
    Language.ENGLISH -> LanguageEntity.ENGLISH
    Language.POLISH -> LanguageEntity.POLISH
    Language.GERMAN -> LanguageEntity.GERMAN
    Language.FRENCH -> LanguageEntity.FRENCH
    Language.RUSSIAN -> LanguageEntity.RUSSIAN
    Language.PORTUGUESE -> LanguageEntity.PORTUGUESE
    Language.SPANISH -> LanguageEntity.SPANISH
    Language.UKRAINIAN -> LanguageEntity.UKRAINIAN
}

