package pl.cuyer.rusthub.data.local.item

import androidx.paging.PagingSource
import database.ItemEntity
import database.ItemSyncEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.DataSyncState
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.ItemSyncMetadata
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import kotlin.time.Instant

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

    override suspend fun replaceItems(
        items: List<ItemSummary>,
        language: Language,
        syncedAt: Instant
    ) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    itemDao.clearItems()
                    itemDao.clearSync()
                    items.forEach { item ->
                        itemDao.upsert(
                            item.toEntity(language)
                        )
                    }
                    itemDao.upsertSync(
                        ItemSyncEntity(
                            language = language.toEntity(),
                            last_success_at = syncedAt.toString(),
                            sync_state = DataSyncState.DONE.name,
                        )
                    )
                }
            }
        }
    }

    override suspend fun clearItems() {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    itemDao.clearItems()
                    itemDao.clearSync()
                }
            }
        }
    }

    override suspend fun isEmpty(language: Language): Boolean {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(true) {
                itemDao.countItems(language.toEntity()) == 0L
            }
        }
    }

    override suspend fun getSyncMetadata(language: Language): ItemSyncMetadata? {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(null) {
                itemDao.getSync(language.toEntity())?.toMetadata()
            }
        }
    }

    override suspend fun markSyncing(language: Language) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val languageEntity = language.toEntity()
                val existing = itemDao.getSync(languageEntity)
                itemDao.upsertSync(
                    ItemSyncEntity(
                        language = languageEntity,
                        last_success_at = existing?.last_success_at,
                        sync_state = DataSyncState.SYNCING.name,
                    )
                )
            }
        }
    }

    override suspend fun markFailed(language: Language) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val languageEntity = language.toEntity()
                val existing = itemDao.getSync(languageEntity)
                itemDao.upsertSync(
                    ItemSyncEntity(
                        language = languageEntity,
                        last_success_at = existing?.last_success_at,
                        sync_state = DataSyncState.FAILED.name,
                    )
                )
            }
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

private fun ItemSyncEntity.toMetadata(): ItemSyncMetadata {
    return ItemSyncMetadata(
        language = language.toDomain(),
        lastSuccessAt = last_success_at?.let(Instant::parse),
        syncState = DataSyncState.valueOf(sync_state)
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

private fun LanguageEntity.toDomain(): Language = Language.valueOf(name)
