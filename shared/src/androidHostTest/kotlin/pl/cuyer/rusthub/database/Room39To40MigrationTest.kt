package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Starts from the exported 39.json, so the rebuild runs on the tables phones really have. */
class Room39To40MigrationTest {
    @Test
    fun migrationLeavesTheItemTablesExactlyAsRoomExportsThem() = withVersion39 { connection ->
        Room39To40Migration.migrate(connection)

        for (table in listOf("itemEntity", "itemSearchHitEntity", "itemRemoteKeyEntity")) {
            for ((type, name, sql) in entity(40, table).statements()) {
                assertEquals(sql, connection.storedSql(type, name), name)
            }
        }
        assertNull(connection.storedSql("table", "itemSyncEntity"))
    }

    @Test
    fun cachedItemsStaySearchableAndTheirPaginationStartsOver() = withVersion39 { connection ->
        connection.execSQL(
            "INSERT INTO itemEntity (id, name, short_name, image, categories, language, description) " +
                "VALUES (-7, 'Assault Rifle', NULL, 'i', 'WEAPONS', 'ENGLISH', 'd')"
        )
        connection.execSQL("INSERT INTO itemRemoteKeyEntity VALUES ('ENGLISH|*|', NULL, 1, 'now')")

        Room39To40Migration.migrate(connection)

        assertEquals(
            listOf("-7", "Assault Rifle", null, "i", "WEAPONS", "ENGLISH", "d", "assault rifle "),
            connection.prepare(
                "SELECT id, name, short_name, image, categories, language, description, " +
                    "search_text FROM itemEntity"
            ).use { row ->
                row.step()
                List(8) { if (row.isNull(it)) null else row.getText(it) }
            },
        )
        assertEquals(
            0L,
            connection.prepare("SELECT COUNT(*) FROM itemRemoteKeyEntity")
                .use { it.step(); it.getLong(0) },
        )
    }

    private fun withVersion39(block: suspend (SQLiteConnection) -> Unit) = runBlocking {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            for (table in listOf("itemEntity", "itemRemoteKeyEntity", "itemSyncEntity")) {
                entity(39, table).statements().forEach { connection.execSQL(it.third) }
            }
            block(connection)
        } finally {
            connection.close()
        }
    }

    private fun entity(version: Int, table: String): JsonObject = Json.parseToJsonElement(
        File("schemas/pl.cuyer.rusthub.database.RustHubDatabase/$version.json").readText()
    ).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
        .map { it.jsonObject }
        .single { it.text("tableName") == table }

    /** Type, name and SQL of the table and its indices, as SQLite stores them. */
    private fun JsonObject.statements(): List<Triple<String, String, String>> {
        val table = text("tableName")
        fun JsonObject.sql() = text("createSql")
            .replace("\${TABLE_NAME}", table).replace("IF NOT EXISTS ", "")
        return listOf(Triple("table", table, sql())) +
            get("indices")?.jsonArray.orEmpty().map { it.jsonObject }
                .map { Triple("index", it.text("name"), it.sql()) }
    }

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    private fun SQLiteConnection.storedSql(type: String, name: String): String? =
        prepare("SELECT sql FROM sqlite_master WHERE type = ? AND name = ?").use { statement ->
            statement.bindText(1, type)
            statement.bindText(2, name)
            if (statement.step()) statement.getText(0) else null
        }
}
