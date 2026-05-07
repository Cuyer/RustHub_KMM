package pl.cuyer.rusthub.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

object LegacyDatabase24ToRoom25Migration : Migration(24, 25) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_searchQueryEntity_query ON searchQueryEntity(query)",
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_itemSearchQueryEntity_query ON itemSearchQueryEntity(query)",
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_monumentSearchQueryEntity_query ON monumentSearchQueryEntity(query)",
        )
    }
}
