package pl.cuyer.rusthub.data.local

import android.content.Context
import android.database.sqlite.SQLiteException
import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import database.ItemEntity
import database.ItemSyncEntity
import database.MonumentEntity
import database.ServerEntity
import pl.cuyer.rusthub.database.RustHubDatabase

/**
 * Po refaktorze (Phase 2 — patrz docs/refactor-server-storage.md) baza nie jest
 * już szyfrowana w spoczynku — wrażliwe dane (tokeny) wynieśliśmy do
 * SecureTokenStorage (Android Keystore + AES/GCM). Reszta tabel to dane
 * publiczne/cache, więc rezygnujemy z SQLCipher: szybszy start aplikacji,
 * mniejszy build, brak fallbacku dla x86.
 */
actual class DatabaseDriverFactory(
    private val context: Context,
) {
    actual fun create(): RustHubDatabase {
        val driver = try {
            createDriver()
        } catch (e: SQLiteException) {
            // Migracja "z brzydkiej strony" — jeśli zostały po starszej wersji
            // pliki SQLCipher (zaszyfrowane), nowa nieszyfrowana ścieżka
            // odbije je wyjątkiem. Bezpieczne wyjście: skasować plik bazy i
            // odtworzyć schemat. Tracimy lokalny cache (paging odbuduje),
            // ale tokeny i tak czytamy ze SecureTokenStorage.
            context.deleteDatabase(DATABASE_NAME)
            createDriver()
        }

        return RustHubDatabase.Companion(
            driver = driver,
            serverEntityAdapter = ServerEntity.Adapter(
                server_statusAdapter = EnumColumnAdapter(),
                server_flagAdapter = EnumColumnAdapter(),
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
        return AndroidSqliteDriver(
            schema = RustHubDatabase.Schema,
            context = context,
            name = DATABASE_NAME,
        )
    }

    private companion object {
        private const val DATABASE_NAME = "RustHubDatabase.db"
    }
}
