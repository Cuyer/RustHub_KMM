package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Monuments gained their no-build volumes in v34.
 *
 * `monumentEntity` is the only copy of the monument catalogue a device holds — the details screen
 * reads it, not the network — so the migration must stay a pure ADD COLUMN. Rebuilding the table
 * would empty the catalogue until the next sync and take the language/type index with it, which is
 * what the paged monument list filters on.
 */
class Room33To34MigrationTest {

    @Test
    fun keepsExistingMonumentRows() = runBlocking {
        withVersion33Database { connection ->
            Room33To34Migration.migrate(connection)

            val rows = connection.prepare(
                "SELECT slug, name, type, usable_entities, language FROM monumentEntity"
            ).use { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            listOf(
                                statement.getText(0),
                                statement.getText(1),
                                statement.getText(2),
                                statement.getText(3),
                                statement.getText(4),
                            )
                        )
                    }
                }
            }

            assertEquals(
                listOf(
                    listOf("launch-site", "Launch Site", "Large", "[]", "ENGLISH")
                ),
                rows,
                "the cached monument must survive the upgrade",
            )
        }
    }

    @Test
    fun leavesBlockersNullUntilTheNextSync() = runBlocking {
        withVersion33Database { connection ->
            Room33To34Migration.migrate(connection)

            connection.prepare("SELECT blockers FROM monumentEntity").use { statement ->
                assertTrue(statement.step(), "expected the migrated row")
                // Null, not "[]": a row written before blockers existed says nothing about
                // whether the monument has any, and the Blockers tab is hidden either way
                // until MonumentSyncCoordinator rewrites the row.
                assertTrue(statement.isNull(0))
            }
        }
    }

    @Test
    fun addsTheColumnWithoutRebuildingTheTable() = runBlocking {
        withVersion33Database { connection ->
            val before = connection.indexNamesOf("monumentEntity")

            Room33To34Migration.migrate(connection)

            assertEquals(
                listOf("slug" to 1),
                connection.primaryKeyOf("monumentEntity"),
                "the primary key must be untouched",
            )
            assertEquals(
                before,
                connection.indexNamesOf("monumentEntity"),
                "ADD COLUMN preserves indices; a rebuild would silently drop the filter index",
            )
            assertTrue(
                "blockers" in connection.columnNamesOf("monumentEntity"),
                "the new column has to exist or Room's TableInfo check rolls the upgrade back",
            )
        }
    }

    @Test
    fun declaresTheColumnNullableWithNoDefault() = runBlocking {
        withVersion33Database { connection ->
            Room33To34Migration.migrate(connection)

            val (notNull, default) = connection.prepare("PRAGMA table_info(monumentEntity)")
                .use { statement ->
                    var found: Pair<Long, String?>? = null
                    while (statement.step()) {
                        if (statement.getText(1) == "blockers") {
                            found = statement.getLong(3) to
                                if (statement.isNull(4)) null else statement.getText(4)
                        }
                    }
                    requireNotNull(found) { "blockers column missing" }
                }

            // The entity declares `val blockers: String?` with no @ColumnInfo default, and
            // Room compares both against the live table.
            assertEquals(0L, notNull)
            assertNull(default)
        }
    }

    /** Mirrors the v33 shape of `monumentEntity` with one monument already cached. */
    private inline fun withVersion33Database(block: (SQLiteConnection) -> Unit) {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `monumentEntity` (
                    `slug` TEXT NOT NULL,
                    `name` TEXT,
                    `type` TEXT,
                    `iconUrl` TEXT,
                    `mapUrls` TEXT,
                    `attributes` TEXT,
                    `spawns` TEXT,
                    `cctv_cameras` TEXT,
                    `usable_entities` TEXT,
                    `npcs` TEXT,
                    `vending_machines` TEXT,
                    `renting` TEXT,
                    `mining` TEXT,
                    `puzzles` TEXT,
                    `language` TEXT,
                    PRIMARY KEY(`slug`)
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE INDEX IF NOT EXISTS `monumentEntity_language_type_index`
                ON `monumentEntity` (`language`, `type`)
                """.trimIndent()
            )
            connection.execSQL(
                """
                INSERT INTO `monumentEntity`
                    (`slug`, `name`, `type`, `usable_entities`, `language`)
                VALUES ('launch-site', 'Launch Site', 'Large', '[]', 'ENGLISH')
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
