package pl.cuyer.rusthub.data.local.backup

import android.app.Application
import android.content.ContextWrapper
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import database.CloneEntity
import database.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.database.RustHubDatabase
import java.io.File
import java.util.UUID
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class PortableCloneLibraryBackupTest {
    @Test
    fun transfersOnlyLocalClonesAndNeverAccountRows() = runBlocking<Unit> {
        val source = Fixture()
        source.database().useDatabase { db ->
            db.cloneDao().upsert(clone)
            db.authDao().upsertUser(UserEntity("1", "private@example.invalid", "private-account",
                "LOCAL", 1, 1, null, null))
        }
        source.backup.prepare()
        assertFalse(source.snapshot.readText().contains("private"))
        val destination = Fixture()
        source.transferTo(destination)
        destination.backup.restore()
        destination.database().useDatabase { db ->
            assertEquals(listOf(clone), db.cloneDao().observe().first())
            assertNull(db.authDao().getUser())
            assertNull(db.authDao().selectLegacyTokens())
        }
    }

    @Test
    fun repeatRestoreIsIdempotentAndPreservesOtherDestinationClones() = runBlocking<Unit> {
        val source = Fixture()
        source.database().useDatabase { it.cloneDao().upsert(clone) }
        source.backup.prepare()
        val destination = Fixture()
        val local = clone.copy(id = "destination-only", created_at = 999)
        destination.database().useDatabase { it.cloneDao().upsert(local) }
        source.transferTo(destination)
        destination.backup.restore()
        destination.backup.restore()
        destination.database().useDatabase {
            assertEquals(setOf(clone, local), it.cloneDao().observe().first().toSet())
        }
        destination.backup.discardSnapshot()
        assertFalse(destination.snapshot.exists())
    }

    @Test
    fun corruptEntryCannotPartiallyChangeTheDestinationLibrary() = runBlocking<Unit> {
        val destination = Fixture()
        destination.database().useDatabase { it.cloneDao().upsert(clone) }
        destination.snapshot.parentFile!!.mkdirs()
        destination.snapshot.writeText("""{"version":1,"clones":[
            {"id":"valid","genes":"GGGYYY","label":null,"quantity":2,"source":"BRED",
             "createdAt":20},
            {"id":"invalid","genes":"BAD","label":null,"quantity":2,"source":"BRED",
             "createdAt":21}]}""")
        assertFails { destination.backup.restore() }
        destination.database().useDatabase {
            assertEquals(listOf(clone), it.cloneDao().observe().first())
        }
    }

    @Test
    fun oldQuantityAndRetiredSourceAreRestoredAsTheLibraryAlreadyDisplaysThem() =
        runBlocking<Unit> {
            val source = Fixture()
            source.database().useDatabase {
                it.cloneDao().upsert(clone.copy(quantity = 99, source = "SCANNED"))
                it.cloneDao().upsert(clone.copy(id = "broken", genes = "BAD"))
            }
            source.backup.prepare()
            val destination = Fixture()
            source.transferTo(destination)
            destination.backup.restore()
            destination.database().useDatabase {
                assertEquals(listOf(clone.copy(quantity = 9, source = "MANUAL")),
                    it.cloneDao().observe().first())
            }
        }

    @Test
    fun missingOrOversizedExportLeavesExistingLocalDataUntouched() = runBlocking<Unit> {
        val fixture = Fixture()
        fixture.database().useDatabase { it.cloneDao().upsert(clone) }
        fixture.backup.restore()
        fixture.snapshot.parentFile!!.mkdirs()
        fixture.snapshot.writeBytes(ByteArray(1024 * 1024 + 1))
        assertFails { fixture.backup.restore() }
        fixture.database().useDatabase {
            assertEquals(listOf(clone), it.cloneDao().observe().first())
        }
    }

    @Test
    fun backupCannotDeleteAnUnreadableLegacyDatabaseOrRunItsRecovery() = runBlocking<Unit> {
        val fixture = Fixture()
        val original = "legacy-encrypted-database".toByteArray()
        fixture.path.parentFile!!.mkdirs()
        fixture.path.writeBytes(original)
        assertFails { fixture.backup.prepare() }
        assertContentEquals(original, fixture.path.readBytes())
        assertFalse(fixture.snapshot.exists())
    }

    private class Fixture {
        private val app: Application = RuntimeEnvironment.getApplication()
        private val id = UUID.randomUUID().toString()
        private val context = object : ContextWrapper(app) {
            override fun getFilesDir(): File = File(app.filesDir, id).also { it.mkdirs() }
        }
        val snapshot = File(context.filesDir, PortableCloneLibraryBackup.SNAPSHOT_PATH)
        val path = app.getDatabasePath("clones-$id.db")
        val backup = PortableCloneLibraryBackup(context, ::database, path)

        fun database() = Room.databaseBuilder<RustHubDatabase>(
            app, path.absolutePath,
        ).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()

        fun transferTo(destination: Fixture) {
            destination.snapshot.parentFile!!.mkdirs()
            snapshot.copyTo(destination.snapshot)
        }
    }

    private suspend fun <T> RustHubDatabase.useDatabase(
        block: suspend (RustHubDatabase) -> T,
    ): T = try { block(this) } finally { close() }

    private val clone = CloneEntity("clone-1", "GGGYYY", "Hemp", 3, "BRED", 1234)
}
