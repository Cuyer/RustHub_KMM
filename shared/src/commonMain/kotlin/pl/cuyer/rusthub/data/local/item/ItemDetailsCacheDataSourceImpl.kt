@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.cuyer.rusthub.data.local.item

import database.ItemDetailsEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toEntity
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.repository.item.local.ItemDetailsCacheDataSource
import kotlin.time.Clock

/** Stores one payload at a time; pruning happens in SQLite, never by loading cached pages. */
class ItemDetailsCacheDataSourceImpl(
    db: RustHubDatabase,
    private val json: Json,
) : ItemDetailsCacheDataSource, Queries(db) {
    private val dao = db.itemDetailsDao()

    override suspend fun get(id: Long, language: Language): RustItem? = withContext(Dispatchers.IO) {
        safeQueryAsync(null) {
            val languageEntity = requireNotNull(language.toEntity())
            val entity = dao.get(id, languageEntity) ?: return@safeQueryAsync null
            val item = entity.decodeItemDetails(json)
            if (item == null) {
                // A damaged/obsolete optional cache entry must not break the details screen.
                dao.delete(id, languageEntity)
                return@safeQueryAsync null
            }
            safeExecuteAsync { dao.touch(id, languageEntity, Clock.System.now().toEpochMilliseconds()) }
            item
        }
    }

    override suspend fun put(id: Long, language: Language, item: RustItem) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val payload = item.encodeItemDetailsCache(id, language, json)
                    ?: return@safeExecuteAsync

                val now = Clock.System.now().toEpochMilliseconds()
                writeTransaction {
                    dao.upsert(
                        ItemDetailsEntity(
                            item_id = id,
                            language = requireNotNull(language.toEntity()),
                            payload = payload,
                            fetched_at = now,
                            last_accessed_at = now,
                        )
                    )
                    dao.prune(MAX_ENTRIES)
                }
            }
        }
    }

    companion object {
        internal const val MAX_ENTRIES = 100
        internal const val MAX_PAYLOAD_BYTES = 1_048_576
    }
}

private fun RustItem.matchesRequest(id: Long, language: Language): Boolean =
    (this.id == null || this.id == id) && (this.language == null || this.language == language)

internal fun RustItem.encodeItemDetailsCache(id: Long, language: Language, json: Json): String? {
    if (!matchesRequest(id, language)) return null
    val payload = json.encodeToString(this)
    val limit = ItemDetailsCacheDataSourceImpl.MAX_PAYLOAD_BYTES
    return payload.takeIf { it.length <= limit && it.encodeToByteArray().size <= limit }
}

internal fun ItemDetailsEntity.decodeItemDetails(json: Json): RustItem? = try {
    json.decodeFromString<RustItem>(payload).takeIf {
        it.matchesRequest(item_id, Language.valueOf(language.name))
    }
} catch (_: SerializationException) {
    null
}
