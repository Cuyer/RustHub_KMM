package pl.cuyer.rusthub.data.local

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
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
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

actual class DatabaseDriverFactory {
    actual fun create(): RustHubDatabase {
        return databaseBuilder()
            .setDriver(BundledSQLiteDriver())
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

    private fun databaseBuilder(): RoomDatabase.Builder<RustHubDatabase> {
        val dbFilePath = documentDirectory() + "/$DATABASE_NAME"
        return Room.databaseBuilder<RustHubDatabase>(
            name = dbFilePath,
        )
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun documentDirectory(): String {
        val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null,
        )
        return requireNotNull(documentDirectory?.path)
    }

    private companion object {
        private const val DATABASE_NAME = "RustHubDatabase.db"
        private val SQLDELIGHT_LEGACY_DESTRUCTIVE_VERSIONS = intArrayOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12,
            13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23,
        )
    }
}
