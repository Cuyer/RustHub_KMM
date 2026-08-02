package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The hourly presence bucket gained an occupancy aggregate in v31.
 *
 * The migration is a pure ADD COLUMN, so the point of these tests is that it stays that way: it
 * must never rebuild `steamPresenceEntity`, because that table is the only copy of the user's
 * cached presence history. The declared defaults also have to match what the entity records in the
 * exported schema, or Room's post-migration TableInfo check rolls the upgrade back and the app
 * crash-loops on every launch.
 */
class Room30To31MigrationTest {

    @Test
    fun keepsExistingPresenceRows() = runBlocking {
        withVersion30Database { connection ->
            Room30To31Migration.migrate(connection)

            val rows = connection.prepare(
                "SELECT steam_id, hour_epoch, persona_state, recorded_at FROM steamPresenceEntity"
            ).use { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            listOf(
                                statement.getText(0),
                                statement.getLong(1),
                                statement.getLong(2),
                                statement.getLong(3),
                            )
                        )
                    }
                }
            }

            assertEquals(
                listOf(listOf<Any>("76561198000000000", 1710000000L, 1L, 1710000123L)),
                rows,
                "the pre-existing sample must survive the upgrade",
            )
        }
    }

    @Test
    fun backfillsTheAggregateAsUnknownOccupancy() = runBlocking {
        withVersion30Database { connection ->
            Room30To31Migration.migrate(connection)

            val aggregate = connection.prepare(
                "SELECT online_quarter_mask, sample_count FROM steamPresenceEntity"
            ).use { statement ->
                assertTrue(statement.step(), "expected the migrated row")
                statement.getLong(0) to statement.getLong(1)
            }

            // sample_count 0 is what the timeline reads as "occupancy unknown", so a row written
            // before the aggregate existed renders the old flat way instead of "never online".
            assertEquals(0L to 0L, aggregate)
        }
    }

    @Test
    fun addsColumnsWithoutRebuildingTheTable() = runBlocking {
        withVersion30Database { connection ->
            val before = connection.indexNamesOf("steamPresenceEntity")

            Room30To31Migration.migrate(connection)

            assertEquals(
                listOf(
                    "steam_id" to 1,
                    "hour_epoch" to 2,
                ),
                connection.primaryKeyOf("steamPresenceEntity"),
                "the composite primary key must be untouched",
            )
            assertEquals(
                before,
                connection.indexNamesOf("steamPresenceEntity"),
                "ADD COLUMN preserves indices; a rebuild would silently drop them",
            )
            assertEquals(
                listOf(
                    "steam_id",
                    "hour_epoch",
                    "persona_state",
                    "recorded_at",
                    "online_quarter_mask",
                    "sample_count",
                ),
                connection.columnNamesOf("steamPresenceEntity"),
            )
        }
    }

    /** Mirrors the v30 shape of `steamPresenceEntity` with one row already cached. */
    private inline fun withVersion30Database(block: (SQLiteConnection) -> Unit) {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `steamPresenceEntity` (
                    `steam_id` TEXT NOT NULL,
                    `hour_epoch` INTEGER NOT NULL,
                    `persona_state` INTEGER NOT NULL,
                    `recorded_at` INTEGER NOT NULL,
                    PRIMARY KEY(`steam_id`, `hour_epoch`)
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE INDEX IF NOT EXISTS `steamPresenceEntity_steam_id_hour_index`
                ON `steamPresenceEntity` (`steam_id`, `hour_epoch`)
                """.trimIndent()
            )
            connection.execSQL(
                """
                INSERT INTO `steamPresenceEntity`
                    (`steam_id`, `hour_epoch`, `persona_state`, `recorded_at`)
                VALUES ('76561198000000000', 1710000000, 1, 1710000123)
                """.trimIndent()
            )
            block(connection)
        } finally {
            connection.close()
        }
    }

    private fun SQLiteConnection.columnNamesOf(table: String): List<String> =
        prepare("PRAGMA table_info($table)").use { statement ->
            buildList {
                while (statement.step()) add(statement.getText(1))
            }
        }

    private fun SQLiteConnection.primaryKeyOf(table: String): List<Pair<String, Int>> =
        prepare("PRAGMA table_info($table)").use { statement ->
            buildList {
                while (statement.step()) {
                    val position = statement.getLong(5).toInt()
                    if (position > 0) add(statement.getText(1) to position)
                }
            }
        }.sortedBy { it.second }

    private fun SQLiteConnection.indexNamesOf(table: String): List<String> =
        prepare("PRAGMA index_list($table)").use { statement ->
            buildList {
                while (statement.step()) add(statement.getText(1))
            }
        }.sorted()
}
