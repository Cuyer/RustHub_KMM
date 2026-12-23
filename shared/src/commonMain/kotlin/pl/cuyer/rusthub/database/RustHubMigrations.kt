package pl.cuyer.rusthub.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Adds the hourly presence occupancy aggregate.
 *
 * Pure ADD COLUMN with NOT NULL DEFAULT 0, so existing rows keep their `persona_state` history and
 * simply report `sample_count = 0`, which the timeline reads as "occupancy unknown" and renders the
 * pre-aggregate way rather than as "never online".
 */
object Room30To31Migration : Migration(30, 31) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE steamPresenceEntity ADD COLUMN online_quarter_mask INTEGER NOT NULL DEFAULT 0"
        )
        connection.execSQL(
            "ALTER TABLE steamPresenceEntity ADD COLUMN sample_count INTEGER NOT NULL DEFAULT 0"
        )
    }
}

object Room29To30Migration : Migration(29, 30) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cloneEntity` (
                `id` TEXT NOT NULL,
                `genes` TEXT NOT NULL,
                `label` TEXT,
                `quantity` INTEGER NOT NULL,
                `source` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}

object Room28To29Migration : Migration(28, 29) {
    override suspend fun migrate(connection: SQLiteConnection) {
        // Denormalise attributes.type into its own column. The monument type
        // filter used to run `attributes LIKE '%type%'` against the serialized
        // JSON, which was unindexed and matched the type name occurring
        // anywhere in the payload.
        connection.execSQL("ALTER TABLE monumentEntity ADD COLUMN type TEXT")

        // Backfill from the existing blob rather than forcing a re-download:
        // monuments only sync on a 7-day job or an explicit pull-to-refresh,
        // so clearing them would leave the list empty for up to a week.
        // json_extract yields the @SerialName value ("Small", "Safe Zones",
        // ...), which is exactly what MonumentType.toDbValue produces.
        connection.execSQL(
            """
            UPDATE monumentEntity
            SET type = json_extract(attributes, '${'$'}.type')
            WHERE attributes IS NOT NULL
            """.trimIndent()
        )

        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS monumentEntity_language_type_index
            ON monumentEntity(language, type)
            """.trimIndent()
        )

        // Orphaned since it was introduced: no repository, no data source and
        // no caller ever read or wrote it.
        connection.execSQL("DROP TABLE IF EXISTS raidPresenceAlertStateEntity")
    }
}

object Room27To28Migration : Migration(27, 28) {
    override suspend fun migrate(connection: SQLiteConnection) {
        // Nullable column, no default — mirrors the npcs/vending_machines pattern
        // in Room26To27Migration so post-migration TableInfo validation passes.
        connection.execSQL(
            "ALTER TABLE serverQueryCacheEntity ADD COLUMN total_items INTEGER"
        )
    }
}

object Room26To27Migration : Migration(26, 27) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE monumentEntity ADD COLUMN npcs TEXT")
        connection.execSQL("ALTER TABLE monumentEntity ADD COLUMN vending_machines TEXT")
        connection.execSQL("ALTER TABLE monumentEntity ADD COLUMN renting TEXT")
    }
}

object Room25To26Migration : Migration(25, 26) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("""
            DELETE FROM searchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM searchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_searchQueryEntity_query
            ON searchQueryEntity(query)
        """.trimIndent())

        connection.execSQL("""
            DELETE FROM itemSearchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM itemSearchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_itemSearchQueryEntity_query
            ON itemSearchQueryEntity(query)
        """.trimIndent())

        connection.execSQL("""
            DELETE FROM monumentSearchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM monumentSearchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_monumentSearchQueryEntity_query
            ON monumentSearchQueryEntity(query)
        """.trimIndent())

        // Normalize the legacy `COLLATE NOCASE` itemEntity indices to BINARY
        // so lookups behave the same on every install. This is cosmetic as far
        // as Room is concerned: TableInfo reads `PRAGMA index_xinfo` but
        // ignores its `coll` column, so collation never affects validation.
        // A v25 database already has the correct `PRIMARY KEY(id)` itemEntity
        // (SQLDelight 24.sqm narrowed it), so no table rebuild is needed here.
        connection.execSQL("DROP INDEX IF EXISTS itemEntity_language_name_index")
        connection.execSQL("DROP INDEX IF EXISTS itemEntity_language_short_name_index")
        connection.execSQL("""
            CREATE INDEX IF NOT EXISTS itemEntity_language_name_index
            ON itemEntity(language, name)
        """.trimIndent())
        connection.execSQL("""
            CREATE INDEX IF NOT EXISTS itemEntity_language_short_name_index
            ON itemEntity(language, short_name)
        """.trimIndent())
    }
}

object LegacyDatabase24ToRoom25Migration : Migration(24, 26) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("""
            DELETE FROM searchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM searchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_searchQueryEntity_query
            ON searchQueryEntity(query)
        """.trimIndent())

        connection.execSQL("""
            DELETE FROM itemSearchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM itemSearchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_itemSearchQueryEntity_query
            ON itemSearchQueryEntity(query)
        """.trimIndent())

        connection.execSQL("""
            DELETE FROM monumentSearchQueryEntity
            WHERE id NOT IN (
                SELECT MAX(id)
                FROM monumentSearchQueryEntity
                GROUP BY query
            )
        """.trimIndent())

        connection.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_monumentSearchQueryEntity_query
            ON monumentSearchQueryEntity(query)
        """.trimIndent())

        // A database still sitting at legacy version 24 carries the
        // `PRIMARY KEY(id, language)` itemEntity introduced by SQLDelight
        // migration 16. The narrowed `PRIMARY KEY(id)` only arrived in
        // SQLDelight migration 24.sqm (24 -> 25), which these users never ran
        // — they updated straight from a 24-era build to the Room build.
        // Room's post-migration TableInfo check compares primary key
        // membership, so `language` reporting primaryKeyPosition = 2 fails
        // validation for the entire chain; the migration then rolls back and
        // the app retries and fails on every launch. Rebuild the table the way
        // 24.sqm did.
        //
        // The rows cannot be carried over: the composite key held one row per
        // (id, language) and the narrowed key has no room for them. 24.sqm
        // dropped them too. ItemCatalogSyncCoordinator re-downloads the
        // catalogue on the next items screen open because its `isEmpty` check
        // short-circuits the 24h freshness window; clearing itemSyncEntity
        // keeps the sync metadata consistent with the now-empty table.
        connection.execSQL("DROP TABLE IF EXISTS itemEntity")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `itemEntity` (
                `id` INTEGER NOT NULL,
                `name` TEXT,
                `short_name` TEXT,
                `image` TEXT,
                `categories` TEXT,
                `language` TEXT NOT NULL,
                `description` TEXT,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        connection.execSQL("""
            CREATE INDEX IF NOT EXISTS itemEntity_language_name_index
            ON itemEntity(language, name)
        """.trimIndent())
        connection.execSQL("""
            CREATE INDEX IF NOT EXISTS itemEntity_language_short_name_index
            ON itemEntity(language, short_name)
        """.trimIndent())
        connection.execSQL("DELETE FROM itemSyncEntity")
    }
}

/**
 * Items move from a fetch-everything catalog sync to network-backed paging
 * (RemoteMediator). This table remembers, per normalized query
 * (language|category|search), the next page to append and whether the server
 * reported the end — so scrolling resumes correctly across process death and
 * works offline against whatever slice is cached.
 */
object Room31To32Migration : Migration(31, 32) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `itemRemoteKeyEntity` (
                `query_key` TEXT NOT NULL,
                `next_page` INTEGER,
                `end_reached` INTEGER NOT NULL,
                `updated_at` TEXT NOT NULL,
                PRIMARY KEY(`query_key`)
            )
            """.trimIndent()
        )
    }
}

/**
 * Adds the anonymous-durability columns. Additive and nullable, so existing rows read
 * back as [pl.cuyer.rusthub.domain.model.AccountDurability.Unknown] until the next
 * auth response fills them in.
 */
object Room32To33Migration : Migration(32, 33) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `userEntity` ADD COLUMN `anon_durable` INTEGER")
        connection.execSQL("ALTER TABLE `userEntity` ADD COLUMN `anon_expires_at` TEXT")
    }
}

/**
 * Adds the monument no-build volumes column.
 *
 * Additive and nullable: rows already on a device read back with no blockers
 * until the next monument sync rewrites them, which is exactly how the Blockers
 * tab is meant to behave for a monument that has none.
 */
object Room33To34Migration : Migration(33, 34) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `monumentEntity` ADD COLUMN `blockers` TEXT")
    }
}

/**
 * Adds optional reference mechanics and a bounded cache of previously opened item details,
 * without removing cached monuments or their filter index.
 * Queue a refresh so upgraded installations receive the new fields immediately when online,
 * instead of waiting for the weekly monument sync. Existing content remains usable offline.
 */
object Room34To35Migration : Migration(34, 35) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `monumentEntity` ADD COLUMN `mechanics` TEXT")
        connection.execSQL("UPDATE `monumentSyncEntity` SET `sync_state` = 'PENDING'")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `itemDetailsEntity` (
                `item_id` INTEGER NOT NULL,
                `language` TEXT NOT NULL,
                `payload` TEXT NOT NULL,
                `fetched_at` INTEGER NOT NULL,
                `last_accessed_at` INTEGER NOT NULL,
                PRIMARY KEY(`item_id`, `language`)
            )
            """.trimIndent()
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `itemDetailsEntity_access_index` " +
                "ON `itemDetailsEntity` (`last_accessed_at`)"
        )
    }
}

/**
 * Adds the console server cache: servers, per-query result pages and their metadata (the same
 * shape as PC's server cache), plus console search history. Pure CREATEs; the SQL is copied
 * verbatim from the exported 36.json, which Room35To36SchemaParityTest holds it to.
 */
object Room35To36Migration : Migration(35, 36) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `consoleServerEntity` (`hash_id` TEXT NOT NULL, " +
                "`favourite` INTEGER NOT NULL DEFAULT 0, `cached_at` INTEGER NOT NULL, " +
                "`name` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`hash_id`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `consoleQueryCacheEntity` (`cache_key` TEXT NOT NULL, " +
                "`last_success_at` TEXT, `sync_state` TEXT NOT NULL, " +
                "`active_generation` INTEGER NOT NULL DEFAULT 0, " +
                "`next_page` INTEGER NOT NULL DEFAULT 0, `end_reached` INTEGER NOT NULL DEFAULT 0, " +
                "`total_items` INTEGER, PRIMARY KEY(`cache_key`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `consoleResultEntity` (`cache_key` TEXT NOT NULL, " +
                "`generation` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "`hash_id` TEXT NOT NULL, PRIMARY KEY(`cache_key`, `generation`, `position`))"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `consoleResultEntity_cache_generation_index` " +
                "ON `consoleResultEntity` (`cache_key`, `generation`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `consoleResultEntity_hash_id_index` " +
                "ON `consoleResultEntity` (`hash_id`)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `consoleSearchQueryEntity` " +
                "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `query` TEXT NOT NULL, " +
                "`timestamp` TEXT NOT NULL)"
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_consoleSearchQueryEntity_query` " +
                "ON `consoleSearchQueryEntity` (`query`)"
        )
    }
}

/**
 * Adds the electricity planner's tables: the offline component catalog and the saved plans.
 * Pure CREATEs; the SQL is copied verbatim from the exported 37.json, which
 * Room36To37SchemaParityTest holds it to.
 */
object Room36To37Migration : Migration(36, 37) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityComponentEntity` " +
                "(`short_name` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`short_name`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityPlanEntity` (`id` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, `updated_at` INTEGER NOT NULL, " +
                "`element_count` INTEGER NOT NULL, `imported` INTEGER NOT NULL, " +
                "`payload` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/**
 * Adds plan sync bookkeeping: three columns on the plans, the pending deletes and the sync
 * checkpoint. The plans table is rebuilt rather than altered so its stored SQL is exactly
 * the exported 38.json (Room37To38SchemaParityTest holds it to that). Every existing plan
 * becomes PENDING, so plans already on phones upload after the update.
 */
object Room37To38Migration : Migration(37, 38) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `electricityPlanEntity` RENAME TO `electricityPlanEntity_v37`"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityPlanEntity` (`id` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, `updated_at` INTEGER NOT NULL, " +
                "`element_count` INTEGER NOT NULL, `imported` INTEGER NOT NULL, " +
                "`payload` TEXT NOT NULL, `server_version` INTEGER, " +
                "`sync_state` TEXT NOT NULL, `unacked_hashes` TEXT, PRIMARY KEY(`id`))"
        )
        connection.execSQL(
            "INSERT INTO `electricityPlanEntity` (`id`, `name`, `updated_at`, " +
                "`element_count`, `imported`, `payload`, `server_version`, `sync_state`, " +
                "`unacked_hashes`) SELECT `id`, `name`, `updated_at`, `element_count`, " +
                "`imported`, `payload`, NULL, 'PENDING', NULL FROM `electricityPlanEntity_v37`"
        )
        connection.execSQL("DROP TABLE `electricityPlanEntity_v37`")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityPlanDeleteEntity` (`id` TEXT NOT NULL, " +
                "`server_version` INTEGER, `unacked_hashes` TEXT, PRIMARY KEY(`id`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityPlanSyncStateEntity` " +
                "(`id` INTEGER NOT NULL, `owner_id` TEXT, `cursor` INTEGER NOT NULL, " +
                "`last_pull_at` INTEGER NOT NULL, `last_attempt_failed` INTEGER NOT NULL, " +
                "`plan_limit` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/**
 * Adds the industrial parts' offline lists: adaptor containers and items. Pure CREATEs; the
 * SQL is copied verbatim from the exported 39.json, which Room38To39SchemaParityTest holds
 * it to.
 */
object Room38To39Migration : Migration(38, 39) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityContainerEntity` " +
                "(`short_name` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`short_name`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `electricityItemEntity` " +
                "(`short_name` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`short_name`))"
        )
    }
}

/**
 * Keys items by id and language, since an item has the same id in every language, and adds the
 * folded search text and the server's search hits. Cached rows survive for offline use, with only
 * ASCII folded; every remote key is dropped so the next online visit writes them again in full.
 * The SQL is the exported 40.json, which Room39To40MigrationTest holds it to.
 */
object Room39To40Migration : Migration(39, 40) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `itemEntity` RENAME TO `itemEntity_v39`")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `itemEntity` (`id` INTEGER NOT NULL, `name` TEXT, " +
                "`short_name` TEXT, `image` TEXT, `categories` TEXT, `language` TEXT NOT NULL, " +
                "`description` TEXT, `search_text` TEXT NOT NULL, PRIMARY KEY(`id`, `language`))"
        )
        connection.execSQL(
            "INSERT INTO `itemEntity` (`id`, `name`, `short_name`, `image`, `categories`, " +
                "`language`, `description`, `search_text`) SELECT `id`, `name`, `short_name`, " +
                "`image`, `categories`, `language`, `description`, " +
                "lower(COALESCE(`name`, '') || ' ' || COALESCE(`short_name`, '')) " +
                "FROM `itemEntity_v39`"
        )
        // Takes its indices along, which frees their names.
        connection.execSQL("DROP TABLE `itemEntity_v39`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `itemEntity_language_name_index` " +
                "ON `itemEntity` (`language`, `name`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `itemEntity_language_short_name_index` " +
                "ON `itemEntity` (`language`, `short_name`)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `itemSearchHitEntity` (`query_key` TEXT NOT NULL, " +
                "`item_id` INTEGER NOT NULL, PRIMARY KEY(`query_key`, `item_id`))"
        )
        connection.execSQL("DELETE FROM `itemRemoteKeyEntity`")
        // Unused since the remote keys took over freshness.
        connection.execSQL("DROP TABLE IF EXISTS `itemSyncEntity`")
    }
}
