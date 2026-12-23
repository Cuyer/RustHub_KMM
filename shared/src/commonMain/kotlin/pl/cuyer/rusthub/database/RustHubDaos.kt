package pl.cuyer.rusthub.database

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import database.CloneEntity
import database.ConsoleQueryCacheEntity
import database.ConsoleResultEntity
import database.ConsoleSearchQueryEntity
import database.ConsoleServerEntity
import database.ElectricityComponentEntity
import database.ElectricityContainerEntity
import database.ElectricityItemEntity
import database.ElectricityPlanDeleteEntity
import database.ElectricityPlanEntity
import database.ElectricityPlanSyncStateEntity
import database.ElectricityPlanRow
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
import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.data.local.model.LanguageEntity

@Dao
interface ServerDao {
    @Upsert
    suspend fun upsert(entity: ServerEntity)

    @Query(
        """
        SELECT se.*
        FROM serverResultEntity result
        JOIN serverQueryCacheEntity cache
          ON cache.cache_key = result.cache_key
         AND cache.active_generation = result.generation
        JOIN serverEntity se ON se.id = result.server_id
        WHERE cache.cache_key = :cacheKey
        ORDER BY result.position
        """,
    )
    fun findServersPagedFiltered(cacheKey: String): PagingSource<Int, ServerEntity>

    @Query("SELECT * FROM serverEntity WHERE id = :id")
    fun observeById(id: Long): Flow<ServerEntity?>

    @Query("DELETE FROM serverEntity")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM serverEntity")
    suspend fun count(): Long

    @Query("UPDATE serverEntity SET favourite = :favourite WHERE id = :id")
    suspend fun updateFavourite(id: Long, favourite: Long)

    @Query("UPDATE serverEntity SET subscribed = :subscribed WHERE id = :id")
    suspend fun updateSubscription(id: Long, subscribed: Long)
}

@Dao
interface ServerQueryCacheDao {
    @Query("SELECT * FROM serverQueryCacheEntity WHERE cache_key = :cacheKey")
    suspend fun get(cacheKey: String): ServerQueryCacheEntity?

    @Query("SELECT total_items FROM serverQueryCacheEntity WHERE cache_key = :cacheKey")
    fun observeResultCount(cacheKey: String): Flow<Long?>

    @Upsert
    suspend fun upsert(entity: ServerQueryCacheEntity)

    @Query(
        """
        SELECT COUNT(*)
        FROM serverResultEntity result
        JOIN serverQueryCacheEntity cache
          ON cache.cache_key = result.cache_key
         AND cache.active_generation = result.generation
        WHERE cache.cache_key = :cacheKey
        """,
    )
    suspend fun countActiveResults(cacheKey: String): Long

    @Upsert
    suspend fun upsertResult(entity: ServerResultEntity)

    @Query(
        """
        SELECT server_id
        FROM serverResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun getServerIdsForGeneration(cacheKey: String, generation: Long): List<Long>

    @Query(
        """
        SELECT COALESCE(MAX(position) + 1, 0)
        FROM serverResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun nextPosition(cacheKey: String, generation: Long): Long

    @Query(
        """
        DELETE FROM serverResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun deleteResultsForGeneration(cacheKey: String, generation: Long)

    @Query(
        """
        DELETE FROM serverResultEntity
        WHERE cache_key = :cacheKey
          AND generation != :activeGeneration
        """,
    )
    suspend fun deleteStaleResults(cacheKey: String, activeGeneration: Long)

    @Query(
        """
        DELETE FROM serverResultEntity
        WHERE server_id = :serverId
          AND cache_key LIKE :cacheKeyPattern
        """,
    )
    suspend fun removeServerFromCachesWithFilter(serverId: Long, cacheKeyPattern: String)

    @Query("SELECT * FROM serverQueryCacheEntity WHERE cache_key LIKE :cacheKeyPattern")
    suspend fun getCachesByPattern(cacheKeyPattern: String): List<ServerQueryCacheEntity>

    @Query("DELETE FROM serverResultEntity")
    suspend fun clearResults()

    @Query("DELETE FROM serverQueryCacheEntity")
    suspend fun clearCaches()
}

@Dao
interface FiltersDao {
    @Query("SELECT * FROM filtersEntity WHERE id = :id")
    fun observe(id: String): Flow<FiltersEntity?>

    @Query("SELECT * FROM filtersEntity WHERE id = :id")
    suspend fun get(id: String): FiltersEntity?

    @Upsert
    suspend fun upsert(entity: FiltersEntity)

    @Query("DELETE FROM filtersEntity")
    suspend fun clear()
}

@Dao
interface FiltersOptionsDao {
    @Query("SELECT * FROM filtersOptionsEntity WHERE id = :id")
    fun observe(id: String): Flow<FiltersOptionsEntity?>

    @Upsert
    suspend fun upsert(entity: FiltersOptionsEntity)

    @Query("DELETE FROM filtersOptionsEntity")
    suspend fun clear()
}

@Dao
interface SearchQueryDao {
    @Query("SELECT * FROM searchQueryEntity ORDER BY timestamp DESC")
    fun observe(): Flow<List<SearchQueryEntity>>

    @Query(
        """
        INSERT INTO searchQueryEntity (query, timestamp)
        VALUES (:query, :timestamp)
        ON CONFLICT(query) DO UPDATE SET timestamp = excluded.timestamp
        """,
    )
    suspend fun upsert(query: String, timestamp: String)

    @Query("DELETE FROM searchQueryEntity")
    suspend fun clear()

    @Query("DELETE FROM searchQueryEntity WHERE query = :query")
    suspend fun deleteByQuery(query: String)

    /**
     * Drops everything past the [keep] most recent entries. The table had no
     * pruning at all, so it grew for the life of the install.
     */
    @Query(
        """
        DELETE FROM searchQueryEntity
        WHERE query NOT IN (
            SELECT query FROM searchQueryEntity ORDER BY timestamp DESC LIMIT :keep
        )
        """,
    )
    suspend fun trimTo(keep: Int)
}

@Dao
interface ItemSearchQueryDao {
    @Query("SELECT * FROM itemSearchQueryEntity ORDER BY timestamp DESC")
    fun observe(): Flow<List<ItemSearchQueryEntity>>

    @Query(
        """
        INSERT INTO itemSearchQueryEntity (query, timestamp)
        VALUES (:query, :timestamp)
        ON CONFLICT(query) DO UPDATE SET timestamp = excluded.timestamp
        """,
    )
    suspend fun upsert(query: String, timestamp: String)

    @Query("DELETE FROM itemSearchQueryEntity")
    suspend fun clear()

    @Query("DELETE FROM itemSearchQueryEntity WHERE query = :query")
    suspend fun deleteByQuery(query: String)
}

@Dao
interface MonumentSearchQueryDao {
    @Query("SELECT * FROM monumentSearchQueryEntity ORDER BY timestamp DESC")
    fun observe(): Flow<List<MonumentSearchQueryEntity>>

    @Query(
        """
        INSERT INTO monumentSearchQueryEntity (query, timestamp)
        VALUES (:query, :timestamp)
        ON CONFLICT(query) DO UPDATE SET timestamp = excluded.timestamp
        """,
    )
    suspend fun upsert(query: String, timestamp: String)

    @Query("DELETE FROM monumentSearchQueryEntity")
    suspend fun clear()

    @Query("DELETE FROM monumentSearchQueryEntity WHERE query = :query")
    suspend fun deleteByQuery(query: String)
}

@Dao
interface FavouriteSyncDao {
    @Upsert
    suspend fun upsert(entity: FavouriteSyncEntity)

    @Query("SELECT * FROM favouriteSyncEntity WHERE sync_state = 'PENDING'")
    suspend fun getPending(): List<FavouriteSyncEntity>

    @Query("DELETE FROM favouriteSyncEntity WHERE server_id = :serverId")
    suspend fun delete(serverId: Long)

    @Query("DELETE FROM favouriteSyncEntity")
    suspend fun clear()
}

@Dao
interface SubscriptionSyncDao {
    @Upsert
    suspend fun upsert(entity: SubscriptionSyncEntity)

    @Query("SELECT * FROM subscriptionSyncEntity WHERE sync_state = 'PENDING'")
    suspend fun getPending(): List<SubscriptionSyncEntity>

    @Query("DELETE FROM subscriptionSyncEntity WHERE server_id = :serverId")
    suspend fun delete(serverId: Long)

    @Query("DELETE FROM subscriptionSyncEntity")
    suspend fun clear()
}

@Dao
interface PurchaseSyncDao {
    @Upsert
    suspend fun upsert(entity: PurchaseSyncEntity)

    @Query("SELECT * FROM purchaseSyncEntity WHERE sync_state = 'PENDING'")
    suspend fun getPending(): List<PurchaseSyncEntity>

    @Query("DELETE FROM purchaseSyncEntity WHERE token = :token")
    suspend fun delete(token: String)

    @Query("DELETE FROM purchaseSyncEntity")
    suspend fun clear()
}

@Dao
interface AuthDao {
    @Upsert
    suspend fun upsertUser(entity: UserEntity)

    @Query("DELETE FROM userEntity")
    suspend fun deleteUser()

    @Query("SELECT * FROM userEntity LIMIT 1")
    fun observeUser(): Flow<UserEntity?>

    @Query("SELECT * FROM userEntity LIMIT 1")
    suspend fun getUser(): UserEntity?

    @Query("UPDATE userEntity SET email_confirmed = :confirmed WHERE id = :id")
    suspend fun updateEmailConfirmed(id: String, confirmed: Long)

    @Query("UPDATE userEntity SET subscribed = :subscribed WHERE id = :id")
    suspend fun updateSubscribed(id: String, subscribed: Long)

    @Query("SELECT * FROM userTokenMigrationEntity LIMIT 1")
    suspend fun selectLegacyTokens(): UserTokenMigrationEntity?

    @Query("DELETE FROM userTokenMigrationEntity")
    suspend fun clearLegacyTokens()
}

@Dao
interface ItemDao {
    @Upsert
    suspend fun upsert(entities: List<ItemEntity>)

    @Insert
    suspend fun insert(entities: List<ItemEntity>)

    @Query("DELETE FROM itemEntity WHERE language = :language")
    suspend fun clearItems(language: LanguageEntity)

    @Upsert
    suspend fun upsertSearchHits(entities: List<ItemSearchHitEntity>)

    @Query("DELETE FROM itemSearchHitEntity WHERE query_key = :queryKey")
    suspend fun clearSearchHits(queryKey: String)

    @Upsert
    suspend fun upsertRemoteKey(entity: ItemRemoteKeyEntity)

    @Query("SELECT * FROM itemRemoteKeyEntity WHERE query_key = :queryKey")
    suspend fun getRemoteKey(queryKey: String): ItemRemoteKeyEntity?

    /** [before] is an ISO instant, which sorts as text. */
    @Query("DELETE FROM itemRemoteKeyEntity WHERE updated_at < :before")
    suspend fun deleteRemoteKeysOlderThan(before: String)

    @Query(
        """
        DELETE FROM itemSearchHitEntity
        WHERE query_key NOT IN (SELECT query_key FROM itemRemoteKeyEntity)
        """,
    )
    suspend fun deleteOrphanedSearchHits()

    /**
     * Items holding every word of [tokensJson] (a JSON array of `ItemQuery.tokens`), plus those
     * the server returned for the same search. An empty array matches everything.
     *
     * Short-name hits come first in a search: someone typing "ak" or "sar" wants the weapon, not
     * every display name that happens to contain those letters. Otherwise the order is the
     * server's, by name, so a page appended from the network lands at the end of the list.
     *
     * A scan with a sort, on purpose: about 1,500 rows per language, once per submitted search.
     */
    @Query(
        """
        SELECT *
        FROM itemEntity
        WHERE language = :language
          AND (:category IS NULL OR categories LIKE '%' || :category || '%')
          AND (
            NOT EXISTS (
              SELECT 1 FROM json_each(:tokensJson) AS token
              WHERE instr(search_text, token.value) = 0
            )
            OR id IN (SELECT item_id FROM itemSearchHitEntity WHERE query_key = :queryKey)
          )
        ORDER BY
          CASE WHEN EXISTS (
            SELECT 1 FROM json_each(:tokensJson) AS token
            WHERE instr(lower(COALESCE(short_name, '')), token.value) = 0
          ) THEN 1 ELSE 0 END,
          name,
          id
        """,
    )
    fun findPagedFiltered(
        tokensJson: String,
        queryKey: String,
        category: String?,
        language: LanguageEntity,
    ): PagingSource<Int, ItemEntity>
}

@Dao
interface ItemDetailsDao {
    @Upsert
    suspend fun upsert(entity: ItemDetailsEntity)

    @Query("SELECT * FROM itemDetailsEntity WHERE item_id = :id AND language = :language")
    suspend fun get(id: Long, language: LanguageEntity): ItemDetailsEntity?

    @Query("DELETE FROM itemDetailsEntity WHERE item_id = :id AND language = :language")
    suspend fun delete(id: Long, language: LanguageEntity)

    @Query(
        "UPDATE itemDetailsEntity SET last_accessed_at = :now " +
            "WHERE item_id = :id AND language = :language"
    )
    suspend fun touch(id: Long, language: LanguageEntity, now: Long)

    @Query(PRUNE_ITEM_DETAILS_SQL)
    suspend fun prune(maxEntries: Int)
}

internal const val PRUNE_ITEM_DETAILS_SQL = """
    DELETE FROM itemDetailsEntity
    WHERE (item_id, language) NOT IN (
        SELECT item_id, language FROM itemDetailsEntity
        ORDER BY last_accessed_at DESC, item_id DESC, language DESC
        LIMIT :maxEntries
    )
"""

@Dao
interface MonumentDao {
    @Upsert
    suspend fun upsert(entity: MonumentEntity)

    @Query("SELECT COUNT(*) FROM monumentEntity WHERE language = :language")
    suspend fun count(language: LanguageEntity): Long

    @Query("DELETE FROM monumentEntity")
    suspend fun clear()

    @Query(
        """
        SELECT *
        FROM monumentEntity
        WHERE (name LIKE '%' || :name || '%' COLLATE NOCASE)
          AND (:type IS NULL OR type = :type)
          AND language = :language
        ORDER BY name
        """,
    )
    fun findPagedFiltered(
        name: String,
        type: String?,
        language: LanguageEntity,
    ): PagingSource<Int, MonumentEntity>

    @Query("SELECT * FROM monumentEntity WHERE slug = :slug AND language = :language")
    fun observeBySlug(slug: String, language: LanguageEntity): Flow<MonumentEntity?>
}

@Dao
interface MonumentSyncDao {
    @Upsert
    suspend fun upsert(entity: MonumentSyncEntity)

    @Query("SELECT * FROM monumentSyncEntity WHERE id = :id")
    fun observe(id: String): Flow<MonumentSyncEntity?>

    @Query("DELETE FROM monumentSyncEntity")
    suspend fun clear()
}

@Dao
interface RaidDao {
    @Query("SELECT * FROM raidEntity ORDER BY dateTime ASC")
    fun observe(): Flow<List<RaidEntity>>

    @Query("SELECT * FROM raidEntity ORDER BY dateTime ASC")
    suspend fun getAll(): List<RaidEntity>

    @Upsert
    suspend fun upsert(entity: RaidEntity)

    @Query("DELETE FROM raidEntity WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM raidEntity")
    suspend fun clear()
}

@Dao
interface SteamUserDao {
    @Query("SELECT * FROM steamUserEntity")
    fun observeAll(): Flow<List<SteamUserEntity>>

    @Upsert
    suspend fun upsert(entity: SteamUserEntity)

    @Query("DELETE FROM steamUserEntity WHERE updated_at < :thresholdEpoch")
    suspend fun pruneOlderThan(thresholdEpoch: Long)

    @Query("DELETE FROM steamUserEntity")
    suspend fun clear()
}

@Dao
interface SteamPresenceDao {
    @Query(
        """
        SELECT * FROM steamPresenceEntity
        WHERE steam_id = :steamId
          AND hour_epoch >= :fromEpoch
          AND hour_epoch < :toEpoch
        ORDER BY hour_epoch ASC
        """,
    )
    fun observeRange(
        steamId: String,
        fromEpoch: Long,
        toEpoch: Long,
    ): Flow<List<SteamPresenceEntity>>

    @Query(
        """
        SELECT * FROM steamPresenceEntity
        WHERE steam_id = :steamId
          AND hour_epoch >= :fromEpoch
          AND hour_epoch < :toEpoch
        ORDER BY hour_epoch ASC
        """,
    )
    suspend fun getRange(
        steamId: String,
        fromEpoch: Long,
        toEpoch: Long,
    ): List<SteamPresenceEntity>

    @Query(
        """
        SELECT * FROM steamPresenceEntity
        WHERE steam_id = :steamId
        ORDER BY recorded_at DESC
        LIMIT 1
        """,
    )
    suspend fun getLatest(steamId: String): SteamPresenceEntity?

    @Upsert
    suspend fun upsert(entity: SteamPresenceEntity)

    @Query("DELETE FROM steamPresenceEntity WHERE hour_epoch < :thresholdEpoch")
    suspend fun pruneOlderThan(thresholdEpoch: Long)

    @Query("DELETE FROM steamPresenceEntity")
    suspend fun clear()
}

@Dao
interface CloneDao {
    @Query("SELECT * FROM cloneEntity ORDER BY created_at DESC")
    fun observe(): Flow<List<CloneEntity>>

    @Upsert
    suspend fun upsert(entity: CloneEntity)

    @Query("DELETE FROM cloneEntity WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cloneEntity")
    suspend fun clear()
}

@Dao
interface ConsoleServerDao {
    @Query(
        """
        SELECT cs.*
        FROM consoleResultEntity result
        JOIN consoleQueryCacheEntity cache
          ON cache.cache_key = result.cache_key
         AND cache.active_generation = result.generation
        JOIN consoleServerEntity cs ON cs.hash_id = result.hash_id
        WHERE cache.cache_key = :cacheKey
        ORDER BY result.position
        """,
    )
    fun pagingSource(cacheKey: String): PagingSource<Int, ConsoleServerEntity>

    @Query("SELECT * FROM consoleServerEntity WHERE hash_id = :hashId")
    suspend fun get(hashId: String): ConsoleServerEntity?

    @Query("SELECT * FROM consoleServerEntity WHERE hash_id = :hashId")
    fun observe(hashId: String): Flow<ConsoleServerEntity?>

    @Upsert
    suspend fun upsert(entity: ConsoleServerEntity)

    @Query("UPDATE consoleServerEntity SET favourite = :favourite WHERE hash_id = :hashId")
    suspend fun setFavourite(hashId: String, favourite: Long)

    @Query("DELETE FROM consoleServerEntity WHERE hash_id = :hashId")
    suspend fun delete(hashId: String)

    @Query("DELETE FROM consoleServerEntity")
    suspend fun clear()
}

@Dao
interface ConsoleQueryCacheDao {
    @Query("SELECT * FROM consoleQueryCacheEntity WHERE cache_key = :cacheKey")
    suspend fun get(cacheKey: String): ConsoleQueryCacheEntity?

    @Query("SELECT total_items FROM consoleQueryCacheEntity WHERE cache_key = :cacheKey")
    fun observeResultCount(cacheKey: String): Flow<Long?>

    @Upsert
    suspend fun upsert(entity: ConsoleQueryCacheEntity)

    @Query(
        """
        SELECT COUNT(*)
        FROM consoleResultEntity result
        JOIN consoleQueryCacheEntity cache
          ON cache.cache_key = result.cache_key
         AND cache.active_generation = result.generation
        WHERE cache.cache_key = :cacheKey
        """,
    )
    suspend fun countActiveResults(cacheKey: String): Long

    @Upsert
    suspend fun upsertResult(entity: ConsoleResultEntity)

    @Query(
        """
        SELECT hash_id
        FROM consoleResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun getHashIdsForGeneration(cacheKey: String, generation: Long): List<String>

    @Query(
        """
        SELECT COALESCE(MAX(position) + 1, 0)
        FROM consoleResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun nextPosition(cacheKey: String, generation: Long): Long

    @Query(
        """
        DELETE FROM consoleResultEntity
        WHERE cache_key = :cacheKey
          AND generation = :generation
        """,
    )
    suspend fun deleteResultsForGeneration(cacheKey: String, generation: Long)

    @Query(
        """
        DELETE FROM consoleResultEntity
        WHERE cache_key = :cacheKey
          AND generation != :activeGeneration
        """,
    )
    suspend fun deleteStaleResults(cacheKey: String, activeGeneration: Long)

    @Query(
        """
        DELETE FROM consoleResultEntity
        WHERE hash_id = :hashId
          AND cache_key LIKE :cacheKeyPattern
        """,
    )
    suspend fun removeFromCaches(hashId: String, cacheKeyPattern: String)

    @Query(
        "UPDATE consoleQueryCacheEntity SET last_success_at = NULL WHERE cache_key LIKE :cacheKeyPattern"
    )
    suspend fun markCachesStale(cacheKeyPattern: String)

    @Query("SELECT * FROM consoleQueryCacheEntity WHERE cache_key LIKE :cacheKeyPattern")
    suspend fun getCachesByPattern(cacheKeyPattern: String): List<ConsoleQueryCacheEntity>

    @Query("DELETE FROM consoleResultEntity")
    suspend fun clearResults()

    @Query("DELETE FROM consoleQueryCacheEntity")
    suspend fun clearCaches()
}

@Dao
interface ConsoleSearchQueryDao {
    @Query("SELECT * FROM consoleSearchQueryEntity ORDER BY timestamp DESC")
    fun observe(): Flow<List<ConsoleSearchQueryEntity>>

    @Query(
        """
        INSERT INTO consoleSearchQueryEntity (query, timestamp)
        VALUES (:query, :timestamp)
        ON CONFLICT(query) DO UPDATE SET timestamp = excluded.timestamp
        """,
    )
    suspend fun upsert(query: String, timestamp: String)

    @Query("DELETE FROM consoleSearchQueryEntity")
    suspend fun clear()

    @Query("DELETE FROM consoleSearchQueryEntity WHERE query = :query")
    suspend fun deleteByQuery(query: String)
}

@Dao
interface ElectricityComponentDao {
    @Query("SELECT * FROM electricityComponentEntity ORDER BY short_name")
    fun observe(): Flow<List<ElectricityComponentEntity>>

    @Insert
    suspend fun insertAll(entities: List<ElectricityComponentEntity>)

    @Query("DELETE FROM electricityComponentEntity")
    suspend fun clear()
}

@Dao
interface ElectricityStorageDao {
    @Query("SELECT * FROM electricityContainerEntity ORDER BY short_name")
    fun observeContainers(): Flow<List<ElectricityContainerEntity>>

    @Query("SELECT * FROM electricityItemEntity ORDER BY short_name")
    fun observeItems(): Flow<List<ElectricityItemEntity>>

    @Insert
    suspend fun insertContainers(entities: List<ElectricityContainerEntity>)

    @Insert
    suspend fun insertItems(entities: List<ElectricityItemEntity>)

    @Query("DELETE FROM electricityContainerEntity")
    suspend fun clearContainers()

    @Query("DELETE FROM electricityItemEntity")
    suspend fun clearItems()
}

@Dao
interface ElectricityPlanDao {
    @Query(
        "SELECT id, name, updated_at, element_count, imported, sync_state " +
            "FROM electricityPlanEntity ORDER BY updated_at DESC"
    )
    fun observeRows(): Flow<List<ElectricityPlanRow>>

    @Query("SELECT * FROM electricityPlanEntity WHERE id = :id")
    suspend fun get(id: String): ElectricityPlanEntity?

    @Insert
    suspend fun insert(entity: ElectricityPlanEntity)

    /**
     * Rewrites an existing plan and leaves `imported` alone. An UPDATE and not an upsert: an
     * autosave that lands after the plan was deleted changes nothing (returns 0). The plan
     * becomes PENDING and keeps its server version, which the next push sends as its base.
     */
    @Query(
        "UPDATE electricityPlanEntity SET name = :name, updated_at = :updatedAt, " +
            "element_count = :elementCount, payload = :payload, sync_state = 'PENDING' " +
            "WHERE id = :id"
    )
    suspend fun update(
        id: String,
        name: String,
        updatedAt: Long,
        elementCount: Long,
        payload: String,
    ): Int

    @Query("DELETE FROM electricityPlanEntity WHERE id = :id")
    suspend fun delete(id: String)

    @Upsert
    suspend fun upsertPendingDelete(entity: ElectricityPlanDeleteEntity)

    @Query("SELECT * FROM electricityPlanDeleteEntity WHERE id = :id")
    suspend fun getPendingDelete(id: String): ElectricityPlanDeleteEntity?
}

/** Plan sync's bookkeeping, used by `ElectricityPlanSyncStoreImpl`. */
@Dao
interface ElectricityPlanSyncDao {
    @Query("SELECT * FROM electricityPlanEntity WHERE id = :id")
    suspend fun getPlan(id: String): ElectricityPlanEntity?

    @Upsert
    suspend fun upsertPlan(entity: ElectricityPlanEntity)

    @Query("DELETE FROM electricityPlanEntity WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query(
        "SELECT id FROM electricityPlanEntity WHERE sync_state = 'PENDING' " +
            "ORDER BY updated_at ASC, id ASC"
    )
    suspend fun pendingPlanIds(): List<String>

    @Query("UPDATE electricityPlanEntity SET sync_state = :state WHERE id = :id")
    suspend fun setState(id: String, state: String)

    @Query("UPDATE electricityPlanEntity SET unacked_hashes = :hashes WHERE id = :id")
    suspend fun setUnacked(id: String, hashes: String?)

    @Query(
        "UPDATE electricityPlanEntity SET server_version = :version, sync_state = :state, " +
            "unacked_hashes = NULL WHERE id = :id"
    )
    suspend fun markServerVersion(id: String, version: Long?, state: String)

    @Query("UPDATE electricityPlanEntity SET sync_state = 'INVALID' WHERE id IN (:ids)")
    suspend fun markInvalid(ids: List<String>)

    @Query(
        "UPDATE electricityPlanEntity SET sync_state = 'PENDING' WHERE sync_state = 'OVER_LIMIT'"
    )
    suspend fun releaseOverLimit()

    @Query(
        "UPDATE electricityPlanEntity SET server_version = NULL, unacked_hashes = NULL, " +
            "sync_state = 'PENDING'"
    )
    suspend fun forgetServerState()

    @Query("DELETE FROM electricityPlanEntity WHERE sync_state = 'SYNCED'")
    suspend fun deleteSyncedPlans()

    @Query("DELETE FROM electricityPlanEntity")
    suspend fun deleteAllPlans()

    @Query(
        "SELECT (SELECT COUNT(*) FROM electricityPlanDeleteEntity) + " +
            "(SELECT COUNT(*) FROM electricityPlanEntity WHERE sync_state = 'PENDING')"
    )
    suspend fun pendingCount(): Int

    @Query("SELECT * FROM electricityPlanDeleteEntity ORDER BY id ASC")
    suspend fun pendingDeletes(): List<ElectricityPlanDeleteEntity>

    @Query("SELECT * FROM electricityPlanDeleteEntity WHERE id = :id")
    suspend fun getPendingDelete(id: String): ElectricityPlanDeleteEntity?

    @Upsert
    suspend fun upsertPendingDelete(entity: ElectricityPlanDeleteEntity)

    @Query("DELETE FROM electricityPlanDeleteEntity WHERE id = :id")
    suspend fun deletePendingDelete(id: String)

    @Query("DELETE FROM electricityPlanDeleteEntity")
    suspend fun deleteAllPendingDeletes()

    @Query("SELECT * FROM electricityPlanSyncStateEntity WHERE id = 0")
    suspend fun getCheckpoint(): ElectricityPlanSyncStateEntity?

    @Query("SELECT * FROM electricityPlanSyncStateEntity WHERE id = 0")
    fun observeCheckpoint(): Flow<ElectricityPlanSyncStateEntity?>

    @Upsert
    suspend fun upsertCheckpoint(entity: ElectricityPlanSyncStateEntity)

    @Query("DELETE FROM electricityPlanSyncStateEntity")
    suspend fun deleteCheckpoint()
}
