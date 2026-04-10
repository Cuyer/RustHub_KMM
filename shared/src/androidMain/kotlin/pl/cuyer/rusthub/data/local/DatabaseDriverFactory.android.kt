package pl.cuyer.rusthub.data.local

import android.content.Context
import android.database.sqlite.SQLiteException
import android.os.Build
import android.util.Base64
import android.util.Log
import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import database.FiltersEntity
import database.ItemEntity
import database.ItemSyncEntity
import database.MonumentEntity
import database.ServerEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual class DatabaseDriverFactory(
    private val context: Context,
    private val passphrase: String? = null
) {
    actual fun create(): RustHubDatabase {
        val driver = try {
            createDriver()
        } catch (e: SQLiteException) {
            context.deleteDatabase(DATABASE_NAME)
            createDriver()
        }

        return RustHubDatabase.Companion(
            driver = driver,
            serverEntityAdapter = ServerEntity.Adapter(
                map_nameAdapter = EnumColumnAdapter(),
                server_flagAdapter = EnumColumnAdapter(),
                regionAdapter = EnumColumnAdapter(),
                difficultyAdapter = EnumColumnAdapter(),
                wipe_scheduleAdapter = EnumColumnAdapter(),
                wipe_typeAdapter = EnumColumnAdapter(),
                server_statusAdapter = EnumColumnAdapter()
            ),
            filtersEntityAdapter = FiltersEntity.Adapter(
                map_nameAdapter = EnumColumnAdapter(),
                server_flagAdapter = EnumColumnAdapter(),
                regionAdapter = EnumColumnAdapter(),
                difficultyAdapter = EnumColumnAdapter(),
                wipe_scheduleAdapter = EnumColumnAdapter(),
                sort_orderAdapter = EnumColumnAdapter(),
                filterAdapter = EnumColumnAdapter()
            ),
            itemEntityAdapter = ItemEntity.Adapter(
                languageAdapter = EnumColumnAdapter()
            ),
            itemSyncEntityAdapter = ItemSyncEntity.Adapter(
                languageAdapter = EnumColumnAdapter()
            ),
            monumentEntityAdapter = MonumentEntity.Adapter(
                languageAdapter = EnumColumnAdapter(),
            )
        )
    }

    private fun createDriver(): AndroidSqliteDriver {
        if (!AndroidEnvironmentConfigHolder.requireConfig().useEncryptedDb) {
            return createUnencryptedDriver()
        }

        if (!isSqlCipherSupportedAbi()) {
            Log.w(
                TAG,
                "SQLCipher disabled: unsupported ABI(s) ${Build.SUPPORTED_ABIS.joinToString()}. " +
                    "Opening unencrypted database for compatibility."
            )
            return createUnencryptedDriver()
        }

        return try {
            loadSqlCipherLibraries()
            createEncryptedDriver()
        } catch (e: UnsatisfiedLinkError) {
            Log.e(
                TAG,
                "SQLCipher failed to load on supported ABI(s). Refusing to downgrade encryption.",
                e
            )
            throw e
        }
    }

    private fun loadSqlCipherLibraries() {
        if (sqlCipherLoaded) {
            return
        }

        synchronized(lock) {
            if (sqlCipherLoaded) {
                return
            }

            runCatching {
                System.loadLibrary("sqlcipher")
            }.onSuccess {
                sqlCipherLoaded = true
            }.onFailure { loadError ->
                Log.e(TAG, "Unable to load SQLCipher native library", loadError)
                throw loadError
            }
        }
    }

    private fun createEncryptedDriver(): AndroidSqliteDriver {
        val factory = SupportOpenHelperFactory(
            Base64.decode(requireNotNull(passphrase), Base64.NO_WRAP)
        )
        return AndroidSqliteDriver(
            schema = RustHubDatabase.Schema,
            context = context,
            name = DATABASE_NAME,
            factory = factory
        )
    }

    private fun createUnencryptedDriver(): AndroidSqliteDriver {
        return AndroidSqliteDriver(
            schema = RustHubDatabase.Schema,
            context = context,
            name = DATABASE_NAME
        )
    }

    private fun isSqlCipherSupportedAbi(): Boolean {
        val supportedAbis = setOf("arm64-v8a", "armeabi-v7a")
        return Build.SUPPORTED_ABIS.any { it in supportedAbis }
    }

    private companion object {
        private const val DATABASE_NAME = "RustHubDatabase.db"
        private const val TAG = "DatabaseDriverFactory"
        private val lock = Any()
        @Volatile private var sqlCipherLoaded = false
    }
}
