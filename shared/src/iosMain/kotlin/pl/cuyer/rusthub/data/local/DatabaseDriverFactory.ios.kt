package pl.cuyer.rusthub.data.local

import app.cash.sqldelight.EnumColumnAdapter
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import database.FiltersEntity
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
                languageAdapter = EnumColumnAdapter()
            )
        )
    }
}
