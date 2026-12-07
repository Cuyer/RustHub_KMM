package pl.cuyer.rusthub.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Room35To36MigrationTest {
    @Test
    fun migrationAddsTheFourConsoleTablesAndKeepsThePcCache() = runBlocking {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL(
                "CREATE TABLE serverEntity (id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL)"
            )
            connection.execSQL("INSERT INTO serverEntity VALUES (7, 'Rustoria')")

            Room35To36Migration.migrate(connection)

            val tables = connection.prepare(
                "SELECT name FROM sqlite_master WHERE type = 'table'"
            ).use { statement ->
                buildList { while (statement.step()) add(statement.getText(0)) }
            }
            for (table in listOf(
                "consoleServerEntity",
                "consoleQueryCacheEntity",
                "consoleResultEntity",
                "consoleSearchQueryEntity",
            )) {
                assertTrue(table in tables, "$table missing from $tables")
            }
            connection.prepare("SELECT name FROM serverEntity WHERE id = 7").use { statement ->
                assertTrue(statement.step())
                assertEquals("Rustoria", statement.getText(0))
            }
        } finally {
            connection.close()
        }
    }
}
