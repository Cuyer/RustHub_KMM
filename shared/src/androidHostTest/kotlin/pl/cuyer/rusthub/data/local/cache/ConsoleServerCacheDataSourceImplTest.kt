package pl.cuyer.rusthub.data.local.cache

import androidx.paging.PagingSource
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.data.local.payload.toDomain
import pl.cuyer.rusthub.data.local.payload.toPayload
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.isFresh
import pl.cuyer.rusthub.domain.model.toCacheKey
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Robolectric because Room recognises an upsert conflict by the message of
// android.database.SQLException, which the plain-JVM android.jar stub drops. Any error the data
// source swallows still fails the test: CrashReporter cannot start Firebase here and throws.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ConsoleServerCacheDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ConsoleServerCacheDataSourceImpl

    private val allKey = ConsoleQuery().toCacheKey()
    private val favouritesKey = ConsoleQuery(tab = ConsoleListTab.FAVOURITES).toCacheKey()

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ConsoleServerCacheDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun replaceWritesANewGenerationAndDropsTheOldRows() = runBlocking {
        source.replaceResults(allKey, listOf(server("a"), server("b")), 1, 2, T0)
        source.replaceResults(allKey, listOf(server("c")), 1, 1, T0)

        assertEquals(2L, source.getMetadata(allKey)?.activeGeneration)
        assertEquals(listOf("c"), listed(allKey))
        assertEquals(emptyList(), db.consoleQueryCacheDao().getHashIdsForGeneration(allKey, 1L))
    }

    @Test
    fun appendSkipsServersAlreadyInTheActiveGeneration() = runBlocking {
        source.replaceResults(allKey, listOf(server("a"), server("b")), 3, 6, T0)
        source.appendResults(allKey, 1, listOf(server("b"), server("c")), 3, 6, T0)

        assertEquals(listOf("a", "b", "c"), listed(allKey))
        assertEquals(3L, source.getActiveResultCount(allKey))
    }

    // Unfollowing deletes a row in the middle; a later page must not overwrite the tail.
    @Test
    fun appendAfterARemovalKeepsEveryRow() = runBlocking {
        source.replaceResults(favouritesKey, listOf(server("a"), server("b"), server("c")), 3, 9, T0)
        source.onFollowChanged("b", following = false)
        source.appendResults(favouritesKey, 1, listOf(server("d")), 3, 9, T0)

        assertEquals(listOf("a", "c", "d"), listed(favouritesKey))
    }

    @Test
    fun favouriteColumnOverlaysThePayloadOnRead() = runBlocking {
        source.upsertServer(server("a", isFavorite = false))
        source.onFollowChanged("a", following = true)
        assertTrue(source.getServer("a")!!.isFavorite)

        source.onFollowChanged("a", following = false)
        assertFalse(source.getServer("a")!!.isFavorite)
    }

    @Test
    fun followChangeMakesFavouritesCachesStale() = runBlocking {
        val now = Clock.System.now()
        source.replaceResults(favouritesKey, listOf(server("a")), 1, 1, now)
        source.replaceResults(allKey, listOf(server("a")), 1, 1, now)

        source.onFollowChanged("b", following = true)

        assertFalse(source.getMetadata(favouritesKey)!!.isFresh(5.minutes, now))
        assertTrue(source.getMetadata(allKey)!!.isFresh(5.minutes, now))
    }

    @Test
    fun unfollowRemovesTheRowFromFavouritesCachesOnly() = runBlocking {
        source.replaceResults(favouritesKey, listOf(server("a"), server("b")), 1, 2, T0)
        source.replaceResults(allKey, listOf(server("a"), server("b")), 1, 2, T0)

        source.onFollowChanged("a", following = false)

        assertEquals(listOf("b"), listed(favouritesKey))
        assertEquals(listOf("a", "b"), listed(allKey))
    }

    @Test
    fun forecastOlderThanTheLiveGraceReadsAsAbsent() {
        val now = Instant.parse("2026-12-07T12:00:00Z")
        val missed = server("a", nextWipeAt = now - 3.hours).toPayload().toDomain(false, now)
        val wipingNow = server("a", nextWipeAt = now - 1.hours).toPayload().toDomain(false, now)

        assertNull(missed.nextWipeAt)
        assertEquals(now - 1.hours, wipingNow.nextWipeAt)
    }

    @Test
    fun payloadRoundTripsEveryField() {
        val now = Instant.parse("2026-12-07T12:00:00Z")
        val full = server("a", isFavorite = true, nextWipeAt = now + 1.hours)

        assertEquals(full, full.toPayload().toDomain(isFavorite = true, now = now))
    }

    @Test
    fun observeResultCountEmitsTotalItemsForTheKey() = runBlocking {
        source.replaceResults(allKey, listOf(server("a")), 2, 42, T0)
        assertEquals(42, source.observeResultCount(allKey).first())

        source.replaceResults(favouritesKey, listOf(server("a")), 1, null, T0)
        assertNull(source.observeResultCount(favouritesKey).first())
    }

    @Test
    fun committedFollowsRecordEveryFollowChange() = runBlocking {
        source.onFollowChanged("a", following = true)
        source.onFollowChanged("b", following = false)

        assertEquals(mapOf("a" to true, "b" to false), source.committedFollows.value)
    }

    // Sign-out and account switches run clearAll: the next account must not inherit the hearts.
    @Test
    fun clearAllForgetsCommittedFollows() = runBlocking {
        source.onFollowChanged("a", following = true)

        source.clearAll()

        assertEquals(emptyMap(), source.committedFollows.value)
    }

    @Test
    fun clearAllEmptiesEveryConsoleTable() = runBlocking {
        source.replaceResults(allKey, listOf(server("a")), 1, 1, T0)
        source.upsertServer(server("b"))

        source.clearAll()

        assertNull(source.getServer("a"))
        assertNull(source.getServer("b"))
        assertNull(source.getMetadata(allKey))
        assertEquals(0L, source.getActiveResultCount(allKey))
    }

    private suspend fun listed(cacheKey: String): List<String> {
        val result = source.pagingSource(cacheKey).load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false)
        )
        return (result as PagingSource.LoadResult.Page).data.map { it.hash_id }
    }

    private fun server(
        hashId: String,
        isFavorite: Boolean = false,
        nextWipeAt: Instant? = null,
    ) = ConsoleServer(
        hashId = hashId,
        name = "Server $hashId",
        platform = ConsolePlatform.PSN,
        maxPlayers = 100,
        seed = 1234L,
        worldSize = 3500,
        teamLimit = 4,
        gatherRate = 2.0,
        tags = listOf("vanilla"),
        isFavorite = isFavorite,
        lastWipeAt = Instant.parse("2026-12-04T19:00:00Z"),
        nextWipeAt = nextWipeAt,
        lastSeenAt = Instant.parse("2026-12-07T11:00:00Z"),
        monuments = listOf(ConsoleMonument("airfield", 1), ConsoleMonument("bandit_camp", 2)),
    )

    private companion object {
        val T0: Instant = Instant.parse("2026-12-07T10:00:00Z")
    }
}
