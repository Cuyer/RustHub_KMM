package pl.cuyer.rusthub.data.local.cache

import androidx.paging.PagingSource
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.toCacheKey
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

// Robolectric for the same reason as ConsoleServerCacheDataSourceImplTest: Room recognises an
// upsert conflict by the message of android.database.SQLException.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ServerQueryCacheDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ServerQueryCacheDataSourceImpl

    private val favourites = ServerFilter.FAVOURITES.name
    private val favouritesKey = ServerQuery(filter = ServerFilter.FAVOURITES).toCacheKey(null)

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ServerQueryCacheDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    // Unfollowing leaves a gap, so a position counted from the rows lands on the last one.
    @Test
    fun followAfterAnUnfollowKeepsEveryRow() = runBlocking {
        replace(1L, 2L, 3L, totalPages = 1)
        cacheServer(9L)

        source.removeServerFromCachesWithFilter(2L, favourites)
        source.addServerToCachesWithFilter(9L, favourites)

        assertEquals(listOf(1L, 3L, 9L), listed())
    }

    // A follow lands past the first page, where page x size would put the next one.
    @Test
    fun appendAfterAFollowKeepsTheFollowedServer() = runBlocking {
        replace(1L, 2L, 3L, totalPages = 2)
        cacheServer(9L)

        source.addServerToCachesWithFilter(9L, favourites)
        append(4L, 5L)

        assertEquals(listOf(1L, 2L, 3L, 9L, 4L, 5L), listed())
    }

    private suspend fun replace(vararg ids: Long, totalPages: Int) = source.replaceResults(
        cacheKey = favouritesKey,
        servers = ids.map(::server),
        pageSize = PAGE_SIZE,
        totalPages = totalPages,
        totalItems = ids.size,
        syncedAt = T0,
        updateMetadataWhenUnchanged = true,
    )

    private suspend fun append(vararg ids: Long) = source.appendResults(
        cacheKey = favouritesKey,
        page = 1,
        servers = ids.map(::server),
        totalPages = 2,
        totalItems = 5,
        syncedAt = T0,
    )

    /** The followed server is on screen in another list, so its row is already cached. */
    private suspend fun cacheServer(id: Long) = source.replaceResults(
        cacheKey = ServerQuery().toCacheKey(null),
        servers = listOf(server(id)),
        pageSize = PAGE_SIZE,
        totalPages = 1,
        totalItems = 1,
        syncedAt = T0,
        updateMetadataWhenUnchanged = true,
    )

    private suspend fun listed(): List<Long> {
        val result = db.serverDao().findServersPagedFiltered(favouritesKey).load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false)
        )
        return (result as PagingSource.LoadResult.Page).data.map { it.id }
    }

    private fun server(id: Long) = ServerInfo(id = id, name = "Server $id")

    private companion object {
        const val PAGE_SIZE = 3
        val T0: Instant = Instant.parse("2026-12-23T10:00:00Z")
    }
}
