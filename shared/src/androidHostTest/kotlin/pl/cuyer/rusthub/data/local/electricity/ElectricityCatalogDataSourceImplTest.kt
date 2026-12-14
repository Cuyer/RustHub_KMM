package pl.cuyer.rusthub.data.local.electricity

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import database.ElectricityComponentEntity
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.andSwitch
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.waterPump
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Robolectric because any error the data source swallows reaches CrashReporter, which cannot
// start Firebase here and throws: a broken query fails the test instead of passing silently.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityCatalogDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ElectricityCatalogDataSourceImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ElectricityCatalogDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    @Test
    fun replaceCatalogRoundTripsEveryField() = runBlocking {
        source.replaceCatalog(listOf(waterPump, andSwitch))

        // By short name, every field equal.
        assertEquals(listOf(andSwitch, waterPump), source.observeCatalog().first())
    }

    @Test
    fun replaceCatalogDropsItemsMissingFromTheNewList() = runBlocking {
        source.replaceCatalog(listOf(waterPump, andSwitch))
        source.replaceCatalog(listOf(waterPump))

        assertEquals(listOf(waterPump), source.observeCatalog().first())
    }

    @Test
    fun aRowThatNoLongerDecodesIsSkipped() = runBlocking {
        source.replaceCatalog(listOf(waterPump))
        db.electricityComponentDao().insertAll(listOf(ElectricityComponentEntity("broken", "{")))

        assertEquals(listOf(waterPump), source.observeCatalog().first())
    }

    @Test
    fun aReplaceNeverEmitsAnEmptyCatalog() = runBlocking {
        source.replaceCatalog(listOf(andSwitch))
        val seen = CopyOnWriteArrayList<List<ElectricityComponent>>()
        val collector = launch(Dispatchers.IO) { source.observeCatalog().collect { seen += it } }
        withTimeout(5_000) { while (seen.isEmpty()) delay(10) }

        // A long insert widens the window an observer would see between a clear and an insert.
        val many = (1..2_000).map { waterPump.copy(shortName = "pump.%04d".format(it)) }
        source.replaceCatalog(many)
        withTimeout(10_000) { while (seen.last() != many) delay(10) }
        collector.cancel()

        assertTrue(seen.none { it.isEmpty() }, "${seen.map { it.size }}")
    }

    @Test
    fun aReplaceThatFailsPartWayKeepsTheOldCatalog() = runBlocking {
        source.replaceCatalog(listOf(andSwitch))

        // A repeated short name fails the insert after the clear has run: the transaction
        // must undo the clear.
        try {
            source.replaceCatalog(listOf(waterPump, waterPump))
        } catch (_: Throwable) {
            // The swallowed error reaches CrashReporter, which fails to start without Firebase
            // here, and that surfaces as an Error rather than an Exception.
        }

        assertEquals(listOf(andSwitch), source.observeCatalog().first())
    }
}
