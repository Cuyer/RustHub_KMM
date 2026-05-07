package pl.cuyer.rusthub.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import pl.cuyer.rusthub.database.LegacyDatabase24ToRoom25Migration
import pl.cuyer.rusthub.database.Room25To26Migration
import pl.cuyer.rusthub.database.RustHubDatabase

actual class DatabaseDriverFactory(
    private val context: Context,
) {
    actual fun create(): RustHubDatabase {
        return databaseBuilder(context)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(LegacyDatabase24ToRoom25Migration, Room25To26Migration)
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

    private companion object {
        private const val DATABASE_NAME = "RustHubDatabase.db"
        private val SQLDELIGHT_LEGACY_DESTRUCTIVE_VERSIONS = intArrayOf(
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12,
            13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23,
        )
    }
}
