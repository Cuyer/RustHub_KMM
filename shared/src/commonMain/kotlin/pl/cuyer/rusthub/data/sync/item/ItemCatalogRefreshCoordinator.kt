package pl.cuyer.rusthub.data.sync.item

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import pl.cuyer.rusthub.util.KeyedSingleFlightRunner

/**
 * Downloads the whole item catalog of a language at most once a day, so search and browsing work
 * offline on every item and not only on the pages someone scrolled through. The catalog is small
 * (about 1,500 rows, 15 requests of ~6 KB, served from the CDN).
 *
 * All or nothing: a download that fails, or that does not add up to the total the server reports,
 * leaves the cache as it was and is tried again on the next visit.
 */
class ItemCatalogRefreshCoordinator(
    private val repository: ItemRepository,
    private val dataSource: ItemDataSource,
) {
    private val runner = KeyedSingleFlightRunner<Unit>()

    suspend fun refreshIfStale(language: Language) {
        val contentLanguage = if (language == Language.POLISH) Language.ENGLISH else language
        runner.run(contentLanguage.name) {
            val key = dataSource.getRemoteKey(ItemQuery(contentLanguage))
            if (key != null && key.end_reached && key.isFresh()) return@run
            fetchCatalog(contentLanguage)?.let { dataSource.replaceCatalog(it, contentLanguage) }
        }
    }

    private suspend fun fetchCatalog(language: Language): List<ItemSummary>? {
        val items = LinkedHashMap<Long, ItemSummary>()
        var page = 1
        while (true) {
            val result = repository.getItems(
                page = page,
                size = PAGE_SIZE,
                category = null,
                language = language,
                searchQuery = null,
            ).first()
            val response = (result as? Result.Success)?.data ?: return null
            response.items.associateByTo(items) { it.id }
            if (page >= response.totalPages) {
                val isComplete = items.isNotEmpty() && items.size.toLong() == response.totalItems
                return items.values.toList().takeIf { isComplete }
            }
            page++
        }
    }

    private companion object {
        /** The server's own cap. */
        const val PAGE_SIZE = 100
    }
}
