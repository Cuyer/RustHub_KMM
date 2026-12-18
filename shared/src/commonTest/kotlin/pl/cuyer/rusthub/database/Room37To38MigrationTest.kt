package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Room37To38MigrationTest {
    @Test
    fun existingPlansKeepTheirContentAndBecomePending() = runBlocking {
        withVersion37 { connection ->
            connection.execSQL(
                "INSERT INTO electricityPlanEntity VALUES ('a', 'Base', 5, 2, 1, '{\"id\":\"a\"}')"
            )

            Room37To38Migration.migrate(connection)

            connection.prepare(
                "SELECT name, updated_at, element_count, imported, payload, server_version, " +
                    "sync_state, unacked_hashes FROM electricityPlanEntity WHERE id = 'a'"
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals("Base", statement.getText(0))
                assertEquals(5L, statement.getLong(1))
                assertEquals(2L, statement.getLong(2))
                assertEquals(1L, statement.getLong(3))
                assertEquals("{\"id\":\"a\"}", statement.getText(4))
                assertTrue(statement.isNull(5))
                assertEquals("PENDING", statement.getText(6))
                assertTrue(statement.isNull(7))
            }
        }
    }

    @Test
    fun theSyncCheckpointStartsEmpty() = runBlocking {
        withVersion37 { connection ->
            Room37To38Migration.migrate(connection)

            connection.prepare("SELECT COUNT(*) FROM electricityPlanSyncStateEntity").use {
                assertTrue(it.step())
                assertEquals(0L, it.getLong(0))
            }
            connection.prepare("SELECT COUNT(*) FROM electricityPlanDeleteEntity").use {
                assertTrue(it.step())
                assertEquals(0L, it.getLong(0))
            }
            connection.prepare(
                "SELECT name FROM sqlite_master WHERE name = 'electricityPlanEntity_v37'"
            ).use { assertFalse(it.step()) }
        }
    }

    private suspend fun withVersion37(block: suspend (SQLiteConnection) -> Unit) {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            Room36To37Migration.migrate(connection)
            block(connection)
        } finally {
            connection.close()
        }
    }
}
