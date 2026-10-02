package pl.cuyer.rusthub.domain.repository.item.local

import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem

/** Bounded, best-effort storage of complete reference pages already opened by the player. */
interface ItemDetailsCacheDataSource {
    suspend fun get(id: Long, language: Language): RustItem?
    suspend fun put(id: Long, language: Language, item: RustItem)
}
