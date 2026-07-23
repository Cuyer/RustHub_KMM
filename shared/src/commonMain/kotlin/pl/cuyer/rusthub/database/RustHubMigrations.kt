package pl.cuyer.rusthub.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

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