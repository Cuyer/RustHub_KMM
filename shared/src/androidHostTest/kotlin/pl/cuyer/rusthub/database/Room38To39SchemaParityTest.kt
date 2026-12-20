package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Room validates the migrated schema when it opens the database and crashes the app on any
 * mismatch, so the hand-written migration must create exactly what the exported schema says.
 */
class Room38To39SchemaParityTest {
    @Test
    fun migrationCreatesTheStorageTablesExactlyAsRoomExportsThem() = runBlocking {
        val schema = Json.parseToJsonElement(
            File("schemas/pl.cuyer.rusthub.database.RustHubDatabase/39.json").readText()
        ).jsonObject
        val entities = schema.getValue("database").jsonObject.getValue("entities").jsonArray
            .map { it.jsonObject }
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            Room36To37Migration.migrate(connection)
            Room37To38Migration.migrate(connection)
            Room38To39Migration.migrate(connection)

            for (table in ELECTRICITY_TABLES) {
                val entity = entities.single { it.text("tableName") == table }
                assertEquals(
                    entity.text("createSql").asStored(table),
                    connection.storedSql("table", table),
                    table,
                )
                for (index in entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject }) {
                    val name = index.text("name")
                    assertEquals(
                        index.text("createSql").asStored(table),
                        connection.storedSql("index", name),
                        name,
                    )
                }
            }
        } finally {
            connection.close()
        }
    }

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    /** SQLite keeps the statement from the object's name on, without `IF NOT EXISTS`. */
    private fun String.asStored(table: String): String =
        replace("\${TABLE_NAME}", table).replace("IF NOT EXISTS ", "")

    private fun SQLiteConnection.storedSql(type: String, name: String): String? =
        prepare("SELECT sql FROM sqlite_master WHERE type = ? AND name = ?").use { statement ->
            statement.bindText(1, type)
            statement.bindText(2, name)
            if (statement.step()) statement.getText(0) else null
        }

    private companion object {
        val ELECTRICITY_TABLES = listOf(
            "electricityContainerEntity",
            "electricityItemEntity",
        )
    }
}
