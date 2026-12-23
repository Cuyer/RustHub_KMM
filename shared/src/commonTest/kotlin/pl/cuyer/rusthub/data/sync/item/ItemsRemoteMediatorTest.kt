package pl.cuyer.rusthub.data.sync.item

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

@OptIn(ExperimentalPagingApi::class)
class ItemsRemoteMediatorTest {

    private class FakeRepository : ItemRepository {
        val requestedPages = mutableListOf<Pair<Int, Int>>()
        var totalPages = 3
        var error: Throwable? = null
        var searchQueries = mutableListOf<String?>()

        override fun getItems(
            page: Int,
            size: Int,
            category: ItemCategory?,
            language: Language,
            searchQuery: String?,
        ): Flow<Result<ItemsResponse>> {
            requestedPages += page to size
            searchQueries += searchQuery
            error?.let { return flowOf(Result.Error(it)) }
            val items = List(size) { index ->
                ItemSummary(id = (page * 1000 + index).toLong(), name = "item-$page-$index")
            }
            return flowOf(
                Result.Success(
                    ItemsResponse(
                        page = page,
                        size = size,
                        totalPages = totalPages,
                        totalItems = (totalPages * size).toLong(),
                        items = items,
                    )
                )
            )
        }

        override fun getItemDetails(id: Long, language: Language): Flow<Result<RustItem>> =
            throw UnsupportedOperationException()
    }

    private class FakeDataSource : ItemDataSource {
        val upserted = mutableListOf<ItemSummary>()
        val keys = mutableMapOf<String, ItemRemoteKeyEntity>()

        override suspend fun getRemoteKey(query: ItemQuery): ItemRemoteKeyEntity? =
            keys[query.cacheKey]

        override suspend fun savePage(
            query: ItemQuery,
            items: List<ItemSummary>,
            nextPage: Int?,
            isFirstPage: Boolean,
        ) {
            upserted += items
            keys[query.cacheKey] = ItemRemoteKeyEntity(
                query_key = query.cacheKey,
                next_page = nextPage,
                end_reached = nextPage == null,
                updated_at = Clock.System.now().toString(),
            )
        }

        override suspend fun replaceCatalog(items: List<ItemSummary>, language: Language) =
            throw UnsupportedOperationException()

        override fun getItemsPagingSource(query: ItemQuery): PagingSource<Int, ItemEntity> =
            throw UnsupportedOperationException()
    }

    private fun mediator(
        repository: FakeRepository,
        dataSource: FakeDataSource,
        query: String? = null,
        category: ItemCategory? = null,
    ) = ItemsRemoteMediator(
        query = ItemQuery(Language.ENGLISH, category, query),
        repository = repository,
        dataSource = dataSource,
    )

    private fun emptyState(pageSize: Int = 50) = PagingState<Int, ItemEntity>(
        pages = emptyList(),
        anchorPosition = null,
        config = PagingConfig(pageSize = pageSize, initialLoadSize = pageSize),
        leadingPlaceholderCount = 0,
    )

    @Test
    fun refreshFetchesPageOneAndStoresNextKey() = runBlocking {
        val repository = FakeRepository()
        val dataSource = FakeDataSource()

        val result = mediator(repository, dataSource).load(LoadType.REFRESH, emptyState())

        assertIs<RemoteMediator.MediatorResult.Success>(result)
        assertFalse(result.endOfPaginationReached)
        assertEquals(listOf(1 to 50), repository.requestedPages)
        assertEquals(50, dataSource.upserted.size)
        val key = dataSource.keys.values.single()
        assertEquals(2, key.next_page)
        assertFalse(key.end_reached)
    }

    @Test
    fun appendContinuesFromStoredKeyAndStopsAtEnd() = runBlocking {
        val repository = FakeRepository().apply { totalPages = 2 }
        val dataSource = FakeDataSource()
        val mediator = mediator(repository, dataSource)

        mediator.load(LoadType.REFRESH, emptyState())
        val append = mediator.load(LoadType.APPEND, emptyState())

        assertIs<RemoteMediator.MediatorResult.Success>(append)
        assertTrue(append.endOfPaginationReached)
        assertEquals(listOf(1 to 50, 2 to 50), repository.requestedPages)
        val key = dataSource.keys.values.single()
        assertTrue(key.end_reached)
        assertNull(key.next_page)

        // A further append never hits the network once the end is recorded.
        val after = mediator.load(LoadType.APPEND, emptyState())
        assertIs<RemoteMediator.MediatorResult.Success>(after)
        assertTrue(after.endOfPaginationReached)
        assertEquals(2, repository.requestedPages.size)
    }

    @Test
    fun networkFailureSurfacesAsMediatorErrorAndKeepsKeys() = runBlocking {
        val repository = FakeRepository()
        val dataSource = FakeDataSource()
        val mediator = mediator(repository, dataSource)
        mediator.load(LoadType.REFRESH, emptyState())
        val keyBefore = dataSource.keys.values.single()

        repository.error = IllegalStateException("offline")
        val result = mediator.load(LoadType.APPEND, emptyState())

        assertIs<RemoteMediator.MediatorResult.Error>(result)
        assertEquals(keyBefore, dataSource.keys.values.single())
    }

    @Test
    fun prependAlwaysEnds() = runBlocking {
        val result = mediator(FakeRepository(), FakeDataSource())
            .load(LoadType.PREPEND, emptyState())
        assertIs<RemoteMediator.MediatorResult.Success>(result)
        assertTrue(result.endOfPaginationReached)
    }

    @Test
    fun distinctQueriesTrackDistinctKeys() = runBlocking {
        val repository = FakeRepository()
        val dataSource = FakeDataSource()

        mediator(repository, dataSource, query = "rifle").load(LoadType.REFRESH, emptyState())
        mediator(repository, dataSource, category = ItemCategory.WEAPONS)
            .load(LoadType.REFRESH, emptyState())

        assertEquals(2, dataSource.keys.size)
        assertEquals(listOf("rifle", null), repository.searchQueries)
    }
}
