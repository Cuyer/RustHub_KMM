package pl.cuyer.rusthub.data.local.item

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
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemQuery
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Robolectric for the same reason as ConsoleServerCacheDataSourceImplTest: Room recognises an
// upsert conflict by the message of android.database.SQLException.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ItemDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ItemDataSourceImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ItemDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun searchIgnoresCaseOutsideAscii() = runBlocking {
        save(Language.RUSSIAN, item(1, "Штурмовая винтовка", "rifle.ak"), item(2, "Печь", "furnace"))

        assertEquals(listOf(1L), listed(Language.RUSSIAN, "штурм"))
    }

    @Test
    fun searchMatchesEveryWordWhateverSeparatesThem() = runBlocking {
        save(
            Language.ENGLISH,
            item(1, "Semi-Automatic Rifle", "rifle.semiauto"),
            item(2, "Assault Rifle", "rifle.ak"),
        )

        assertEquals(listOf(1L), listed(Language.ENGLISH, "rifle semi auto"))
        assertEquals(listOf(2L, 1L), listed(Language.ENGLISH, "Rifle "))
    }

    // Without a search the list follows the server's order; a missing short name is no reason
    // to sink an item to the end.
    @Test
    fun browsingSortsByNameAlone() = runBlocking {
        save(
            Language.ENGLISH,
            item(1, "Wood", "wood"),
            item(2, "Abyss Pack", null),
            item(3, "Hammer", "hammer"),
        )

        assertEquals(listOf(2L, 3L, 1L), listed(Language.ENGLISH, null))
    }

    @Test
    fun shortNameHitsComeFirst() = runBlocking {
        save(
            Language.ENGLISH,
            item(1, "Akimbo Poster", null),
            item(2, "Assault Rifle", "rifle.ak"),
        )

        assertEquals(listOf(2L, 1L), listed(Language.ENGLISH, "ak"))
    }

    // Item ids are the same in every language.
    @Test
    fun anotherLanguageKeepsTheRowsOfTheFirst() = runBlocking {
        save(Language.ENGLISH, item(1, "Furnace", "furnace"))
        save(Language.RUSSIAN, item(1, "Печь", "furnace"))

        assertEquals(listOf(1L), listed(Language.ENGLISH, null))
        assertEquals(listOf(1L), listed(Language.RUSSIAN, null))
    }

    // The server also matches the English name, which a translated row does not carry.
    @Test
    fun itemsTheServerReturnedForASearchAreListed() = runBlocking {
        val search = ItemQuery(Language.RUSSIAN, search = "assault")
        source.savePage(
            search, listOf(item(1, "Штурмовая винтовка", "rifle.ak")), nextPage = 2, isFirstPage = true,
        )
        source.savePage(
            search, listOf(item(2, "Штурмовая винтовка LR-300", "rifle.lr300")),
            nextPage = null, isFirstPage = false,
        )

        assertEquals(listOf(1L, 2L), listed(Language.RUSSIAN, "Assault "))
        assertEquals(emptyList(), listed(Language.RUSSIAN, "door"))
    }

    @Test
    fun aSearchAskedAgainForgetsItsOldHits() = runBlocking {
        val search = ItemQuery(Language.RUSSIAN, search = "assault")
        source.savePage(search, listOf(item(1, "Печь", "furnace")), nextPage = null, isFirstPage = true)
        source.savePage(search, listOf(item(2, "Дверь", "door")), nextPage = null, isFirstPage = true)

        assertEquals(listOf(2L), listed(Language.RUSSIAN, "assault"))
    }

    @Test
    fun theCatalogReplacesItsLanguageAndCompletesEveryPlainList() = runBlocking {
        save(Language.ENGLISH, item(1, "Removed From The Game", "removed"))
        save(Language.RUSSIAN, item(1, "Печь", "furnace"))

        source.replaceCatalog(listOf(item(2, "Furnace", "furnace")), Language.ENGLISH)

        assertEquals(listOf(2L), listed(Language.ENGLISH, null))
        assertEquals(listOf(1L), listed(Language.RUSSIAN, null))
        assertTrue(source.getRemoteKey(ItemQuery(Language.ENGLISH))!!.end_reached)
        assertTrue(source.getRemoteKey(ItemQuery(Language.ENGLISH, ItemCategory.FOOD))!!.end_reached)
    }

    @Test
    fun theCatalogDropsSearchesOlderThanADay() = runBlocking {
        val old = ItemQuery(Language.ENGLISH, search = "old")
        val recent = ItemQuery(Language.ENGLISH, search = "recent")
        for (query in listOf(old, recent)) {
            source.savePage(query, listOf(item(1, "Furnace", "furnace")), null, isFirstPage = true)
        }
        db.itemDao().upsertRemoteKey(
            source.getRemoteKey(old)!!.copy(updated_at = "2026-01-01T00:00:00Z")
        )

        source.replaceCatalog(listOf(item(1, "Furnace", "furnace")), Language.ENGLISH)

        assertNull(source.getRemoteKey(old))
        assertEquals(emptyList(), listed(Language.ENGLISH, "old"))
        assertNotNull(source.getRemoteKey(recent))
        assertEquals(listOf(1L), listed(Language.ENGLISH, "recent"))
    }

    private suspend fun save(language: Language, vararg items: ItemSummary) =
        source.savePage(ItemQuery(language), items.toList(), nextPage = 2, isFirstPage = true)

    private suspend fun listed(language: Language, search: String?): List<Long> {
        val result = source.getItemsPagingSource(ItemQuery(language, search = search)).load(
            PagingSource.LoadParams.Refresh(key = null, loadSize = 50, placeholdersEnabled = false)
        )
        return (result as PagingSource.LoadResult.Page).data.map { it.id }
    }

    private fun item(id: Long, name: String, shortName: String?) =
        ItemSummary(id = id, name = name, shortName = shortName)
}
