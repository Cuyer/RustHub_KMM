package pl.cuyer.rusthub.database

import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import database.CloneEntity
import database.ConsoleQueryCacheEntity
import database.ConsoleResultEntity
import database.ConsoleSearchQueryEntity
import database.ConsoleServerEntity
import database.ElectricityComponentEntity
import database.ElectricityContainerEntity
import database.ElectricityItemEntity
import database.ElectricityPlanEntity
import database.ElectricityPlanDeleteEntity
import database.ElectricityPlanSyncStateEntity
import database.FavouriteSyncEntity
import database.FiltersEntity
import database.FiltersOptionsEntity
import database.ItemEntity
import database.ItemDetailsEntity
import database.ItemSearchHitEntity
import database.ItemSearchQueryEntity
import database.ItemRemoteKeyEntity
import database.MonumentEntity
import database.MonumentSearchQueryEntity
import database.MonumentSyncEntity
import database.PurchaseSyncEntity
import database.RaidEntity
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
        ItemDetailsEntity::class,
        ItemRemoteKeyEntity::class,
        ItemSearchHitEntity::class,
        MonumentEntity::class,
        MonumentSyncEntity::class,
        RaidEntity::class,
        SteamUserEntity::class,
        SteamPresenceEntity::class,
        CloneEntity::class,
        ConsoleServerEntity::class,
        ConsoleQueryCacheEntity::class,
        ConsoleResultEntity::class,
        ConsoleSearchQueryEntity::class,
        ElectricityComponentEntity::class,
        ElectricityPlanEntity::class,
        ElectricityPlanDeleteEntity::class,
        ElectricityPlanSyncStateEntity::class,
        ElectricityContainerEntity::class,
        ElectricityItemEntity::class,
    ],
    version = 40,
    exportSchema = true,
)
@ColumnTypeConverters(RustHubTypeConverters::class)
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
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
    abstract fun itemDetailsDao(): ItemDetailsDao
    abstract fun monumentDao(): MonumentDao
    abstract fun monumentSyncDao(): MonumentSyncDao
    abstract fun raidDao(): RaidDao
    abstract fun steamUserDao(): SteamUserDao
    abstract fun steamPresenceDao(): SteamPresenceDao
    abstract fun cloneDao(): CloneDao
    abstract fun consoleServerDao(): ConsoleServerDao
    abstract fun consoleQueryCacheDao(): ConsoleQueryCacheDao
    abstract fun consoleSearchQueryDao(): ConsoleSearchQueryDao
    abstract fun electricityComponentDao(): ElectricityComponentDao
    abstract fun electricityPlanDao(): ElectricityPlanDao
    abstract fun electricityPlanSyncDao(): ElectricityPlanSyncDao
    abstract fun electricityStorageDao(): ElectricityStorageDao
}

@Suppress("KotlinNoActualForExpect")
expect object RustHubDatabaseConstructor : RoomDatabaseConstructor<RustHubDatabase> {
    override fun initialize(): RustHubDatabase
}

class RustHubTypeConverters {
    @ColumnTypeConverter
    fun serverStatusToString(value: ServerStatusEntity?): String? = value?.name

    @ColumnTypeConverter
    fun stringToServerStatus(value: String?): ServerStatusEntity? =
        value?.let(ServerStatusEntity::valueOf)

    @ColumnTypeConverter
    fun flagToString(value: FlagEntity?): String? = value?.name

    @ColumnTypeConverter
    fun stringToFlag(value: String?): FlagEntity? =
        value?.let(FlagEntity::valueOf)

    @ColumnTypeConverter
    fun languageToString(value: LanguageEntity?): String? = value?.name

    @ColumnTypeConverter
    fun stringToLanguage(value: String?): LanguageEntity? =
        value?.let(LanguageEntity::valueOf)
}
