package pl.cuyer.rusthub.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

object LegacyDatabase24ToRoom25Migration : Migration(24, 25) {
    override fun migrate(connection: SQLiteConnection) {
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
    }
}