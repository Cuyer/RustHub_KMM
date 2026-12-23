package database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import pl.cuyer.rusthub.data.local.model.FlagEntity
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.data.local.model.ServerStatusEntity

@Entity(tableName = "serverEntity")
data class ServerEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(defaultValue = "0") val favourite: Long = 0L,
    @ColumnInfo(defaultValue = "0") val subscribed: Long = 0L,
    val cached_at: Long,
    val name: String,
    val server_ip: String?,
    val server_status: ServerStatusEntity?,
    val server_flag: FlagEntity?,
    val list_payload: String,
    val detail_payload: String?,
)

@Entity(tableName = "serverQueryCacheEntity")
data class ServerQueryCacheEntity(
    @PrimaryKey val cache_key: String,
    val last_success_at: String?,
    val sync_state: String,
    @ColumnInfo(defaultValue = "0") val active_generation: Long = 0L,
    @ColumnInfo(defaultValue = "0") val next_page: Long = 0L,
    @ColumnInfo(defaultValue = "0") val end_reached: Long = 0L,
    val total_items: Long? = null,
)

@Entity(
    tableName = "serverResultEntity",
    primaryKeys = ["cache_key", "generation", "position"],
    indices = [
        Index(
            value = ["cache_key", "generation"],
            name = "serverResultEntity_cache_generation_index",
        ),
        Index(
            value = ["server_id"],
            name = "serverResultEntity_server_id_index",
        ),
    ],
)
data class ServerResultEntity(
    val cache_key: String,
    val generation: Long,
    val position: Long,
    val server_id: Long,
)

@Entity(tableName = "filtersEntity")
data class FiltersEntity(
    @PrimaryKey val id: String,
    val payload: String,
)

@Entity(tableName = "filtersOptionsEntity")
data class FiltersOptionsEntity(
    @PrimaryKey val id: String,
    val options: String,
)

@Entity(
    tableName = "searchQueryEntity",
    indices = [Index(value = ["query"], unique = true)],
)
data class SearchQueryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val timestamp: String,
)

@Entity(
    tableName = "itemSearchQueryEntity",
    indices = [Index(value = ["query"], unique = true)],
)
data class ItemSearchQueryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val timestamp: String,
)

@Entity(
    tableName = "monumentSearchQueryEntity",
    indices = [Index(value = ["query"], unique = true)],
)
data class MonumentSearchQueryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val timestamp: String,
)

@Entity(tableName = "favouriteSyncEntity")
data class FavouriteSyncEntity(
    @PrimaryKey val server_id: Long,
    val action: Long,
    val sync_state: String,
)

@Entity(tableName = "subscriptionSyncEntity")
data class SubscriptionSyncEntity(
    @PrimaryKey val server_id: Long,
    val action: Long,
    val sync_state: String,
)

@Entity(tableName = "purchaseSyncEntity")
data class PurchaseSyncEntity(
    @PrimaryKey val token: String,
    val product_id: String?,
    val sync_state: String,
)

@Entity(tableName = "userEntity")
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String?,
    val username: String,
    @ColumnInfo(defaultValue = "'LOCAL'") val provider: String = "LOCAL",
    @ColumnInfo(defaultValue = "0") val subscribed: Long = 0L,
    @ColumnInfo(defaultValue = "0") val email_confirmed: Long = 0L,
    /**
     * Nullable with no column default, matching the sibling `email` above: null
     * means "the server has not told us yet", which is a real third state and must
     * not collapse into "expiring".
     */
    val anon_durable: Long? = null,
    val anon_expires_at: String? = null,
)

@Entity(tableName = "userTokenMigrationEntity")
data class UserTokenMigrationEntity(
    @PrimaryKey val id: String,
    val access_token: String?,
    val refresh_token: String?,
    val obfuscated_id: String?,
)

@Entity(
    tableName = "itemEntity",
    // The game gives an item the same id in every language.
    primaryKeys = ["id", "language"],
    indices = [
        Index(
            value = ["language", "name"],
            name = "itemEntity_language_name_index",
        ),
        Index(
            value = ["language", "short_name"],
            name = "itemEntity_language_short_name_index",
        ),
    ],
)
data class ItemEntity(
    val id: Long,
    val name: String?,
    val short_name: String?,
    val image: String?,
    val categories: String?,
    val language: LanguageEntity,
    val description: String?,
    /** Name and short name in lower case: SQLite itself only folds ASCII. */
    val search_text: String,
)

/**
 * An item the server returned for a search. The server also matches what the cache does not hold,
 * such as the English name of a translated item, so its answers are kept rather than re-derived.
 */
@Entity(
    tableName = "itemSearchHitEntity",
    primaryKeys = ["query_key", "item_id"],
)
data class ItemSearchHitEntity(
    val query_key: String,
    val item_id: Long,
)

@Entity(tableName = "itemRemoteKeyEntity")
data class ItemRemoteKeyEntity(
    /** The `ItemQuery.cacheKey` this pagination belongs to. */
    @PrimaryKey val query_key: String,
    val next_page: Int?,
    val end_reached: Boolean,
    val updated_at: String,
)

@Entity(
    tableName = "itemDetailsEntity",
    primaryKeys = ["item_id", "language"],
    indices = [Index(value = ["last_accessed_at"], name = "itemDetailsEntity_access_index")],
)
data class ItemDetailsEntity(
    val item_id: Long,
    val language: LanguageEntity,
    val payload: String,
    val fetched_at: Long,
    val last_accessed_at: Long,
)

@Entity(
    tableName = "monumentEntity",
    indices = [
        Index(
            value = ["language", "type"],
            name = "monumentEntity_language_type_index",
        ),
    ],
)
data class MonumentEntity(
    @PrimaryKey val slug: String,
    val name: String?,
    /**
     * Denormalised from `attributes.type`. The filter used to do
     * `attributes LIKE '%type%'` against the serialized JSON blob, which was
     * unindexed and matched the type name occurring anywhere in the payload.
     */
    val type: String?,
    val iconUrl: String?,
    val mapUrls: String?,
    val attributes: String?,
    val spawns: String?,
    val cctv_cameras: String?,
    val usable_entities: String?,
    val blockers: String?,
    val npcs: String?,
    val vending_machines: String?,
    val renting: String?,
    val mining: String?,
    val puzzles: String?,
    val mechanics: String? = null,
    val language: LanguageEntity?,
)

@Entity(tableName = "monumentSyncEntity")
data class MonumentSyncEntity(
    @PrimaryKey val id: String,
    val sync_state: String,
)

@Entity(tableName = "raidEntity")
data class RaidEntity(
    @PrimaryKey val id: String,
    val name: String,
    val dateTime: String,
    val steamIds: String,
    val description: String?,
    @ColumnInfo(defaultValue = "0") val raidStartReminderEnabled: Long = 0L,
    @ColumnInfo(defaultValue = "0") val presenceOfflineToOnlineEnabled: Long = 0L,
    @ColumnInfo(defaultValue = "0") val presenceOnlineToOfflineEnabled: Long = 0L,
)

@Entity(
    tableName = "steamUserEntity",
    indices = [
        Index(
            value = ["updated_at"],
            name = "steamUserEntity_updated_at_index",
        ),
    ],
)
data class SteamUserEntity(
    @PrimaryKey val steam_id: String,
    val avatar: String,
    val persona_name: String,
    val persona_state: Long,
    val last_logoff: Long?,
    val game_id: String?,
    val updated_at: Long,
)

@Entity(
    tableName = "steamPresenceEntity",
    primaryKeys = ["steam_id", "hour_epoch"],
    indices = [
        Index(
            value = ["steam_id", "hour_epoch"],
            name = "steamPresenceEntity_steam_id_hour_index",
        ),
    ],
)
data class SteamPresenceEntity(
    val steam_id: String,
    val hour_epoch: Long,
    val persona_state: Long,
    val recorded_at: Long,
    /**
     * Bit per quarter-hour observed online (bit 0 = :00-:15 … bit 3 = :45-:00). Stored as a scalar
     * because this schema has no list converter; the wire carries the equivalent index list.
     */
    @ColumnInfo(defaultValue = "0") val online_quarter_mask: Long = 0,
    /** Observations the server merged into this hour. 0 means occupancy is unknown. */
    @ColumnInfo(defaultValue = "0") val sample_count: Long = 0,
)

@Entity(
    tableName = "raidPresenceAlertStateEntity",
    primaryKeys = ["raid_id", "steam_id"],
)
data class RaidPresenceAlertStateEntity(
    val raid_id: String,
    val steam_id: String,
    val availability: Long,
    val recorded_at: Long,
)

@Entity(tableName = "cloneEntity")
data class CloneEntity(
    @PrimaryKey val id: String,
    val genes: String,
    val label: String?,
    val quantity: Long,
    val source: String,
    val created_at: Long,
)

/**
 * Console servers cached for offline use, keyed by D11's hashId. One payload (the
 * serialized server) serves both the list row and the details screen.
 */
@Entity(tableName = "consoleServerEntity")
data class ConsoleServerEntity(
    @PrimaryKey val hash_id: String,
    @ColumnInfo(defaultValue = "0") val favourite: Long = 0L,
    val cached_at: Long,
    val name: String,
    val payload: String,
)

@Entity(tableName = "consoleQueryCacheEntity")
data class ConsoleQueryCacheEntity(
    @PrimaryKey val cache_key: String,
    val last_success_at: String?,
    val sync_state: String,
    @ColumnInfo(defaultValue = "0") val active_generation: Long = 0L,
    @ColumnInfo(defaultValue = "0") val next_page: Long = 0L,
    @ColumnInfo(defaultValue = "0") val end_reached: Long = 0L,
    val total_items: Long? = null,
)

@Entity(
    tableName = "consoleResultEntity",
    primaryKeys = ["cache_key", "generation", "position"],
    indices = [
        Index(
            value = ["cache_key", "generation"],
            name = "consoleResultEntity_cache_generation_index",
        ),
        Index(
            value = ["hash_id"],
            name = "consoleResultEntity_hash_id_index",
        ),
    ],
)
data class ConsoleResultEntity(
    val cache_key: String,
    val generation: Long,
    val position: Long,
    val hash_id: String,
)

@Entity(
    tableName = "consoleSearchQueryEntity",
    indices = [Index(value = ["query"], unique = true)],
)
data class ConsoleSearchQueryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val timestamp: String,
)

/** One cached electricity catalog item; [payload] is the catalog data source's JSON record. */
@Entity(tableName = "electricityComponentEntity")
data class ElectricityComponentEntity(
    @PrimaryKey val short_name: String,
    val payload: String,
)

/** One cached adaptor container; [payload] is the storage data source's JSON record. */
@Entity(tableName = "electricityContainerEntity")
data class ElectricityContainerEntity(
    @PrimaryKey val short_name: String,
    val payload: String,
)

/** One cached item for conveyor filters and contents; [payload] as for containers. */
@Entity(tableName = "electricityItemEntity")
data class ElectricityItemEntity(
    @PrimaryKey val short_name: String,
    val payload: String,
)

/**
 * One saved plan: [payload] is ElectricityPlanCodec's JSON; the rest feeds the plans list.
 * [server_version] is the version the server last confirmed (null: never synced),
 * [sync_state] a `PlanSyncState` name, and [unacked_hashes] the comma-separated hashes of
 * pushes the server has not answered yet, newest last.
 */
@Entity(tableName = "electricityPlanEntity")
data class ElectricityPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val updated_at: Long,
    val element_count: Long,
    val imported: Boolean,
    val payload: String,
    val server_version: Long? = null,
    val sync_state: String = "PENDING",
    val unacked_hashes: String? = null,
)

/** A plans-list row: the list never loads the payloads. */
data class ElectricityPlanRow(
    val id: String,
    val name: String,
    val updated_at: Long,
    val element_count: Long,
    val imported: Boolean,
    val sync_state: String,
)

/** A plan deleted on this phone that the server still has to hear about. */
@Entity(tableName = "electricityPlanDeleteEntity")
data class ElectricityPlanDeleteEntity(
    @PrimaryKey val id: String,
    val server_version: Long?,
    val unacked_hashes: String?,
)

/** Where plan sync stands for the account [owner_id]; a single row with [id] 0. */
@Entity(tableName = "electricityPlanSyncStateEntity")
data class ElectricityPlanSyncStateEntity(
    @PrimaryKey val id: Int = 0,
    val owner_id: String?,
    val cursor: Long,
    val last_pull_at: Long,
    val last_attempt_failed: Boolean,
    val plan_limit: Int,
)
