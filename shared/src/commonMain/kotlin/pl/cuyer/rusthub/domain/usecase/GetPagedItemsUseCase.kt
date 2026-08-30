package pl.cuyer.rusthub.domain.usecase

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.data.local.mapper.toItemSummary
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.repository.item.ItemCatalogSyncCoordinator
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * Use case for retrieving paginated items from the local database or remote source.
 *
 * This class is part of the domain layer and adheres to clean architecture principles.
 * It uses Paging3 for pagination and supports filtering by query, category, and language while
 * keeping the local catalog fresh in the background.
 * The `updatedLanguage` variable is used to handle a specific limitation where the Polish language
 * is not supported in the API. If the provided language is Polish, it is replaced with English
 * to ensure compatibility with the API.
 *
 * @property dataSource The data source for retrieving items.
 */
class GetPagedItemsUseCase(
    private val dataSource: ItemDataSource,
    private val syncCoordinator: ItemCatalogSyncCoordinator
) {
    /**
     * Invokes the use case to retrieve a paginated flow of `ItemSummary` objects from local data
     * and trigger a background sync for the active language when needed.
     *
     * @param query The optional search query to filter items by name.
     * @param category The optional category to filter items.
     * @param language The language to filter items. If Polish is provided, it is replaced with English.
     * @return A `Flow` emitting paginated data of `ItemSummary` objects.
     */
    operator fun invoke(
        query: String?,
        category: ItemCategory?,
        language: Language,
    ): Flow<PagingData<ItemSummary>> {
        val updatedLanguage = if (language == Language.POLISH) {
            Language.ENGLISH
        } else {
            language
        }
        return channelFlow {
            val isLocalCatalogEmpty = dataSource.isEmpty(updatedLanguage)
            if (isLocalCatalogEmpty) {
                runCatching {
                    syncCoordinator.refresh(updatedLanguage, force = false)
                }.onFailure {
                    it.rethrowIfCancellation()
                }
            } else {
                launch {
                    runCatching {
                        syncCoordinator.refresh(updatedLanguage, force = false)
                    }.onFailure {
                        it.rethrowIfCancellation()
                    }
                }
            }
            val pager = Pager(
                config = PagingConfig(
                    pageSize = 100,
                    enablePlaceholders = true
                ),
                pagingSourceFactory = {
                    dataSource.getItemsPagingSource(query, category, updatedLanguage)
                }
            )
            launch {
                pager.flow
                    .map { pagingData -> pagingData.map { it.toItemSummary() } }
                    .collectLatest { send(it) }
            }
            awaitClose()
        }
    }
}
