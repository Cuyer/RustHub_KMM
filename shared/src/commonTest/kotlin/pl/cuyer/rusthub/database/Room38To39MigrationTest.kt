package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Room38To39MigrationTest {
    @Test
    fun bothStorageTablesStartEmpty() = runBlocking {
        withVersion38 { connection ->
            Room38To39Migration.migrate(connection)

            for (table in listOf("electricityContainerEntity", "electricityItemEntity")) {
                connection.prepare("SELECT COUNT(*) FROM $table").use {
                    assertTrue(it.step(), table)
                    assertEquals(0L, it.getLong(0), table)
                }
            }
        }
    }

    @Test
    fun existingComponentsSurvive() = runBlocking {
        withVersion38 { connection ->
            connection.execSQL(
                "INSERT INTO electricityComponentEntity VALUES ('ceilinglight', '{\"name\":\"L\"}')"
            )

            Room38To39Migration.migrate(connection)

            connection.prepare(
                "SELECT payload FROM electricityComponentEntity WHERE short_name = 'ceilinglight'"
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals("{\"name\":\"L\"}", statement.getText(0))
            }
        }
    }

    private suspend fun withVersion38(block: suspend (SQLiteConnection) -> Unit) {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            Room36To37Migration.migrate(connection)
            Room37To38Migration.migrate(connection)
            block(connection)
        } finally {
            connection.close()
        }
    }
}
