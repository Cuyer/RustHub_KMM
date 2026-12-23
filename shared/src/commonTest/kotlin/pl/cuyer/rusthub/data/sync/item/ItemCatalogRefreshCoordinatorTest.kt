package pl.cuyer.rusthub.data.sync.item

import androidx.paging.PagingSource
import database.ItemEntity
import database.ItemRemoteKeyEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.ItemsResponse
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.RustItem
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

class ItemCatalogRefreshCoordinatorTest {
    private val catalog = List(250) { ItemSummary(id = it.toLong(), name = "item-$it") }
    private val remote = Remote(catalog)
    private val cache = Cache()
    private val coordinator = ItemCatalogRefreshCoordinator(remote, cache)

    @Test
    fun everyPageIsStoredAtOnceAndPolishUsesEnglish() = runBlocking {
        coordinator.refreshIfStale(Language.POLISH)

        assertEquals(listOf(1, 2, 3), remote.pages)
        assertEquals(mapOf(Language.ENGLISH to catalog), cache.catalogs)
    }

    @Test
    fun aCompleteCatalogIsLeftAloneForADay() = runBlocking {
        cache.key = key(endReached = true, age = 23.hours)
        coordinator.refreshIfStale(Language.ENGLISH)
        assertEquals(emptyList(), remote.pages)

        cache.key = key(endReached = true, age = 25.hours)
        coordinator.refreshIfStale(Language.ENGLISH)
        assertEquals(listOf(1, 2, 3), remote.pages)
    }

    @Test
    fun aPartlyLoadedListDoesNotCountAsTheCatalog() = runBlocking {
        cache.key = key(endReached = false, age = Duration.ZERO)

        coordinator.refreshIfStale(Language.ENGLISH)

        assertEquals(mapOf(Language.ENGLISH to catalog), cache.catalogs)
    }

    @Test
    fun aFailedPageKeepsTheCache() = runBlocking {
        remote.failingPage = 3

        coordinator.refreshIfStale(Language.ENGLISH)

        assertEquals(emptyMap(), cache.catalogs)
    }

    // The catalog shifting between two pages repeats one item and skips another.
    @Test
    fun aDownloadShortOfTheTotalKeepsTheCache() = runBlocking {
        remote.reportedTotal = 251

        coordinator.refreshIfStale(Language.ENGLISH)

        assertEquals(emptyMap(), cache.catalogs)
    }

    private fun key(endReached: Boolean, age: Duration) = ItemRemoteKeyEntity(
        query_key = ItemQuery(Language.ENGLISH).cacheKey,
        next_page = if (endReached) null else 2,
        end_reached = endReached,
        updated_at = (Clock.System.now() - age).toString(),
    )

    private class Remote(private val catalog: List<ItemSummary>) : ItemRepository {
        val pages = mutableListOf<Int>()
        var failingPage: Int? = null
        var reportedTotal = catalog.size

        override fun getItems(
            page: Int,
            size: Int,
            category: ItemCategory?,
            language: Language,
            searchQuery: String?,
        ): Flow<Result<ItemsResponse>> {
            pages += page
            if (page == failingPage) return flowOf(Result.Error(IllegalStateException("offline")))
            val chunks = catalog.chunked(size)
            return flowOf(
                Result.Success(
                    ItemsResponse(page, size, chunks.size, reportedTotal.toLong(), chunks[page - 1])
                )
            )
        }

        override fun getItemDetails(id: Long, language: Language): Flow<Result<RustItem>> =
            throw UnsupportedOperationException()
    }

    private class Cache : ItemDataSource {
        var key: ItemRemoteKeyEntity? = null
        val catalogs = mutableMapOf<Language, List<ItemSummary>>()

        override suspend fun getRemoteKey(query: ItemQuery) =
            key?.takeIf { it.query_key == query.cacheKey }

        override suspend fun replaceCatalog(items: List<ItemSummary>, language: Language) {
            catalogs[language] = items
        }

        override suspend fun savePage(
            query: ItemQuery,
            items: List<ItemSummary>,
            nextPage: Int?,
            isFirstPage: Boolean,
        ) = throw UnsupportedOperationException()

        override fun getItemsPagingSource(query: ItemQuery): PagingSource<Int, ItemEntity> =
            throw UnsupportedOperationException()
    }
}
