package pl.cuyer.rusthub.data.local

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.database.LegacyDatabase24ToRoom25Migration
import pl.cuyer.rusthub.database.Room25To26Migration
import pl.cuyer.rusthub.database.Room26To27Migration
import pl.cuyer.rusthub.database.Room27To28Migration
import pl.cuyer.rusthub.database.Room28To29Migration
import pl.cuyer.rusthub.database.Room29To30Migration
import pl.cuyer.rusthub.database.Room30To31Migration
import pl.cuyer.rusthub.database.Room31To32Migration
import pl.cuyer.rusthub.database.Room32To33Migration
import pl.cuyer.rusthub.database.Room33To34Migration
import pl.cuyer.rusthub.database.Room34To35Migration
import pl.cuyer.rusthub.database.Room35To36Migration
import pl.cuyer.rusthub.database.Room36To37Migration
import pl.cuyer.rusthub.database.Room37To38Migration
import pl.cuyer.rusthub.database.Room38To39Migration
import pl.cuyer.rusthub.database.Room39To40Migration
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.util.CrashReporter
import java.io.File

actual class DatabaseDriverFactory(
    private val context: Context,
) {
    /** Backup reads this file without running migrations or legacy recovery. */
    fun databasePath(): File = context.applicationContext.getDatabasePath(DATABASE_NAME)

    actual fun create(): RustHubDatabase {
        val appContext = context.applicationContext
        val driver = BundledSQLiteDriver()
        runBlocking(Dispatchers.IO) {
            recoverUnreadableLegacyDatabase(appContext, driver)
        }
        return databaseBuilder(appContext)
            .setDriver(driver)
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(
                LegacyDatabase24ToRoom25Migration,
                Room25To26Migration,
                Room26To27Migration,
                Room27To28Migration,
                Room28To29Migration,
                Room29To30Migration,
                Room30To31Migration,
                Room31To32Migration,
                Room32To33Migration,
                Room33To34Migration,
                Room34To35Migration,
                Room35To36Migration,
                Room36To37Migration,
                Room37To38Migration,
                Room38To39Migration,
                Room39To40Migration,
            )
            .fallbackToDestructiveMigrationFrom(
                true,
                *SQLDELIGHT_LEGACY_DESTRUCTIVE_VERSIONS,
            )
            .fallbackToDestructiveMigrationOnDowngrade(true)
            .build()
    }

    private fun databaseBuilder(context: Context): RoomDatabase.Builder<RustHubDatabase> {
        val appContext = context.applicationContext
        val dbFile = appContext.getDatabasePath(DATABASE_NAME)
        return Room.databaseBuilder<RustHubDatabase>(
            context = appContext,
            name = dbFile.absolutePath,
        )
    }

    private fun recoverUnreadableLegacyDatabase(
        context: Context,
        driver: BundledSQLiteDriver,
    ) {
        val dbFile = context.getDatabasePath(DATABASE_NAME)
        if (!dbFile.exists() || isReadablePlainSQLiteDatabase(dbFile, driver)) return

        val deletedByContext = context.deleteDatabase(DATABASE_NAME)
        val deletedFiles = deleteDatabaseFiles(dbFile)
        val message = "[db_diag] reset_unreadable_database " +
            "deletedByContext=$deletedByContext deletedFiles=$deletedFiles"
        Napier.w(tag = TAG, message = message)
        CrashReporter.log(message)
    }

    private fun isReadablePlainSQLiteDatabase(
        dbFile: File,
        driver: BundledSQLiteDriver,
    ): Boolean {
        return hasPlainSQLiteHeader(dbFile) && canPrepareSQLiteStatement(dbFile, driver)
    }

    private fun hasPlainSQLiteHeader(dbFile: File): Boolean {
        if (dbFile.length() < SQLITE_HEADER.size) return false

        return runCatching {
            dbFile.inputStream().use { input ->
                val header = ByteArray(SQLITE_HEADER.size)
                val read = input.read(header)
                read == SQLITE_HEADER.size && header.contentEquals(SQLITE_HEADER)
            }
        }.getOrElse { throwable ->
            Napier.w(
                tag = TAG,
                message = "[db_diag] sqlite_header_read_failed",
                throwable = throwable,
            )
            false
        }
    }

    private fun canPrepareSQLiteStatement(
        dbFile: File,
        driver: BundledSQLiteDriver,
    ): Boolean {
        return runCatching {
            val connection = driver.open(dbFile.absolutePath, SQLITE_OPEN_READONLY)
            connection.use { connection ->
                val statement = connection.prepare("PRAGMA user_version")
                statement.use { statement ->
                    statement.step()
                }
            }
            true
        }.getOrElse { throwable ->
            Napier.w(
                tag = TAG,
                message = "[db_diag] sqlite_probe_failed",
                throwable = throwable,
            )
            false
        }
    }

    private fun deleteDatabaseFiles(dbFile: File): Int {
        return listOf(
            dbFile,
            File("${dbFile.absolutePath}-journal"),
            File("${dbFile.absolutePath}-shm"),
            File("${dbFile.absolutePath}-wal"),
        ).count { file ->
            file.exists() && file.delete()
        }
    }

    private companion object {
        private const val TAG = "db_diag"
        private const val DATABASE_NAME = "RustHubDatabase.db"
        private val SQLITE_HEADER = "SQLite format 3\u0000".encodeToByteArray()
        private val SQLDELIGHT_LEGACY_DESTRUCTIVE_VERSIONS = intArrayOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12,
            13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23,
        )
    }
}
