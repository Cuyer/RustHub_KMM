package pl.cuyer.rusthub.data.local.search

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.SearchQuery
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

// Robolectric for the same reason as ConsoleServerCacheDataSourceImplTest: any error the data
// source swallows reaches CrashReporter, which cannot start Firebase here and throws, so a broken
// query fails the test instead of passing silently.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ConsoleSearchQueryDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ConsoleSearchQueryDataSourceImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ConsoleSearchQueryDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun upsertKeepsOneRowPerQueryWithTheNewestTimestamp() = runBlocking {
        source.upsertQuery(query("rusty", "2026-12-07T10:00:00Z"))
        source.upsertQuery(query("moose", "2026-12-07T11:00:00Z"))
        source.upsertQuery(query("rusty", "2026-12-07T12:00:00Z"))

        val history = source.getQueries().first()

        assertEquals(listOf("rusty", "moose"), history.map { it.query })
        assertEquals(Instant.parse("2026-12-07T12:00:00Z"), history.first().timestamp)
        // The console history has its own table: monument searches never show up here.
        assertEquals(2, db.consoleSearchQueryDao().observe().first().size)
        assertTrue(db.monumentSearchQueryDao().observe().first().isEmpty())
    }

    @Test
    fun deleteByQueryRemovesOnlyThatQuery() = runBlocking {
        source.upsertQuery(query("rusty", "2026-12-07T10:00:00Z"))
        source.upsertQuery(query("moose", "2026-12-07T11:00:00Z"))

        source.deleteByQuery("rusty")

        assertEquals(listOf("moose"), source.getQueries().first().map { it.query })
    }

    @Test
    fun clearQueriesEmptiesHistory() = runBlocking {
        source.upsertQuery(query("rusty", "2026-12-07T10:00:00Z"))
        source.upsertQuery(query("moose", "2026-12-07T11:00:00Z"))

        source.clearQueries()

        assertTrue(source.getQueries().first().isEmpty())
    }

    private fun query(text: String, at: String) =
        SearchQuery(id = null, query = text, timestamp = Instant.parse(at))
}
