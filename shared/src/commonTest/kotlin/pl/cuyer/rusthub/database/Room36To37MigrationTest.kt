package pl.cuyer.rusthub.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Room36To37MigrationTest {
    @Test
    fun migrationAddsTheElectricityTablesAndKeepsExistingRows() = runBlocking {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL(
                "CREATE TABLE cloneEntity (id TEXT NOT NULL PRIMARY KEY, genes TEXT NOT NULL)"
            )
            connection.execSQL("INSERT INTO cloneEntity VALUES ('c1', 'GGGYYY')")

            Room36To37Migration.migrate(connection)

            val tables = connection.prepare(
                "SELECT name FROM sqlite_master WHERE type = 'table'"
            ).use { statement ->
                buildList { while (statement.step()) add(statement.getText(0)) }
            }
            for (table in listOf("electricityComponentEntity", "electricityPlanEntity")) {
                assertTrue(table in tables, "$table missing from $tables")
            }
            connection.prepare("SELECT genes FROM cloneEntity WHERE id = 'c1'").use { statement ->
                assertTrue(statement.step())
                assertEquals("GGGYYY", statement.getText(0))
            }
        } finally {
            connection.close()
        }
    }
}
