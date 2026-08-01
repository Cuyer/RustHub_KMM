package pl.cuyer.rusthub.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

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

        // Defensive: if any user reached v25 with the legacy
        // `COLLATE NOCASE` itemEntity indices (e.g. via an internal build
        // that skipped TableInfo validation), normalize them here too.
        // Idempotent — no-op for users whose indices already match v26.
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

        // The legacy SQLDelight v24 schema created these indices with
        // `COLLATE NOCASE` on the second column. Room's generated schema
        // (v25/v26) declares them without any collation override, so the
        // post-migration TableInfo check fails on the `itemEntity` indices
        // for any user upgrading from SQLDelight v24. Drop and recreate
        // them with BINARY collation so validation passes.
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