package pl.cuyer.rusthub.data.local.electricity

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import database.ElectricityPlanEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.database.RustHubDatabaseConstructor
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlanSummary
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Robolectric because any error the data source swallows reaches CrashReporter, which cannot
// start Firebase here and throws: a broken query fails the test instead of passing silently.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ElectricityPlanDataSourceImplTest {
    private lateinit var db: RustHubDatabase
    private lateinit var source: ElectricityPlanDataSourceImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(factory = { RustHubDatabaseConstructor.initialize() })
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        source = ElectricityPlanDataSourceImpl(db)
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun plan(id: String, updatedAtMs: Long, elements: Int = 0, name: String = id) =
        ElectricityPlan(
            id = id,
            name = name,
            createdAtMs = 1,
            updatedAtMs = updatedAtMs,
            elements = List(elements) { PlacedElement("e$it", "electric.andswitch", 0f, 0f) },
        )

    @Test
    fun insertedPlansListNewestFirst() = runBlocking {
        source.insert(plan("old", 100, elements = 2), imported = false)
        source.insert(plan("new", 200), imported = true)

        assertEquals(
            listOf(
                ElectricityPlanSummary("new", "new", 200, 0, true),
                ElectricityPlanSummary("old", "old", 100, 2, false),
            ),
            source.observePlans().first(),
        )
    }

    @Test
    fun getPlanReadsBackWhatWasInserted() = runBlocking {
        val inserted = plan("p", 100, elements = 1)
        source.insert(inserted, imported = false)

        assertEquals(PlanDecodeResult.Decoded(inserted), source.getPlan("p"))
    }

    @Test
    fun updateReplacesThePlanAndKeepsTheImportedFlag() = runBlocking {
        source.insert(plan("p", 100), imported = true)
        val edited = plan("p", 300, elements = 3, name = "Renamed")

        assertTrue(source.update(edited))
        assertEquals(
            listOf(ElectricityPlanSummary("p", "Renamed", 300, 3, true)),
            source.observePlans().first(),
        )
        assertEquals(PlanDecodeResult.Decoded(edited), source.getPlan("p"))
    }

    @Test
    fun updateOfADeletedPlanDoesNotBringItBack() = runBlocking {
        source.insert(plan("p", 100), imported = false)
        source.delete("p")

        assertFalse(source.update(plan("p", 300)))
        assertEquals(emptyList(), source.observePlans().first())
        assertNull(source.getPlan("p"))
    }

    @Test
    fun aPlanSavedByANewerAppReadsAsNewerSchema() = runBlocking {
        db.electricityPlanDao().insert(
            ElectricityPlanEntity("p", "Future", 1, 0, false, """{"schemaVersion":2}"""),
        )

        assertEquals(PlanDecodeResult.NewerSchema(2), source.getPlan("p"))
    }

    @Test
    fun getPlanOfAnUnknownIdIsNull() = runBlocking {
        assertNull(source.getPlan("nope"))
    }
}
