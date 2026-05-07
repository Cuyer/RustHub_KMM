package pl.cuyer.rusthub.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import database.FavouriteSyncEntity
import database.FiltersEntity
import database.FiltersOptionsEntity
import database.ItemEntity
import database.ItemSearchQueryEntity
import database.ItemSyncEntity
import database.MonumentEntity
import database.MonumentSearchQueryEntity
import database.MonumentSyncEntity
import database.PurchaseSyncEntity
import database.RaidEntity
import database.RaidPresenceAlertStateEntity
import database.SearchQueryEntity
import database.ServerEntity
import database.ServerQueryCacheEntity
import database.ServerResultEntity
import database.SteamPresenceEntity
import database.SteamUserEntity
import database.SubscriptionSyncEntity
import database.UserEntity
import database.UserTokenMigrationEntity
import pl.cuyer.rusthub.data.local.model.FlagEntity
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.data.local.model.ServerStatusEntity

@Database(
    entities = [
        ServerEntity::class,
        ServerQueryCacheEntity::class,
        ServerResultEntity::class,
        FiltersEntity::class,
        FiltersOptionsEntity::class,
        SearchQueryEntity::class,
        ItemSearchQueryEntity::class,
        MonumentSearchQueryEntity::class,
        FavouriteSyncEntity::class,
        SubscriptionSyncEntity::class,
        PurchaseSyncEntity::class,
        UserEntity::class,
        UserTokenMigrationEntity::class,
        ItemEntity::class,
        ItemSyncEntity::class,
        MonumentEntity::class,
        MonumentSyncEntity::class,
        RaidEntity::class,
        SteamUserEntity::class,
        SteamPresenceEntity::class,
        RaidPresenceAlertStateEntity::class,
    ],
    version = 25,
    exportSchema = true,
)
@TypeConverters(RustHubTypeConverters::class)
@ConstructedBy(RustHubDatabaseConstructor::class)
abstract class RustHubDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun serverQueryCacheDao(): ServerQueryCacheDao
    abstract fun filtersDao(): FiltersDao
    abstract fun filtersOptionsDao(): FiltersOptionsDao
    abstract fun searchQueryDao(): SearchQueryDao
    abstract fun itemSearchQueryDao(): ItemSearchQueryDao
    abstract fun monumentSearchQueryDao(): MonumentSearchQueryDao
    abstract fun favouriteSyncDao(): FavouriteSyncDao
    abstract fun subscriptionSyncDao(): SubscriptionSyncDao
    abstract fun purchaseSyncDao(): PurchaseSyncDao
    abstract fun authDao(): AuthDao
    abstract fun itemDao(): ItemDao
    abstract fun monumentDao(): MonumentDao
    abstract fun monumentSyncDao(): MonumentSyncDao
    abstract fun raidDao(): RaidDao
    abstract fun steamUserDao(): SteamUserDao
    abstract fun steamPresenceDao(): SteamPresenceDao
    abstract fun raidPresenceAlertStateDao(): RaidPresenceAlertStateDao
}

@Suppress("KotlinNoActualForExpect")
expect object RustHubDatabaseConstructor : RoomDatabaseConstructor<RustHubDatabase> {
    override fun initialize(): RustHubDatabase
}

class RustHubTypeConverters {
    @TypeConverter
    fun serverStatusToString(value: ServerStatusEntity?): String? = value?.name

    @TypeConverter
    fun stringToServerStatus(value: String?): ServerStatusEntity? =
        value?.let(ServerStatusEntity::valueOf)

    @TypeConverter
    fun flagToString(value: FlagEntity?): String? = value?.name

    @TypeConverter
    fun stringToFlag(value: String?): FlagEntity? =
        value?.let(FlagEntity::valueOf)

    @TypeConverter
    fun languageToString(value: LanguageEntity?): String? = value?.name

    @TypeConverter
    fun stringToLanguage(value: String?): LanguageEntity? =
        value?.let(LanguageEntity::valueOf)
}
