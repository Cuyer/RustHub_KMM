package pl.cuyer.rusthub.data.local

import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import database.ItemEntity
import database.ItemSyncEntity
import database.MonumentEntity
import database.ServerEntity
import pl.cuyer.rusthub.database.RustHubDatabase

actual class DatabaseDriverFactory {
    actual fun create(): RustHubDatabase {
        val driver = NativeSqliteDriver(
            schema = RustHubDatabase.Schema,
            name = "RustHubDatabase.db"
        )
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
                languageAdapter = EnumColumnAdapter()
            )
        )
    }
}
