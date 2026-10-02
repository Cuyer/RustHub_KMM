package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Room34To35MigrationTest {
    @Test
    fun retainsCachedMonumentsAndFilterIndexWhileRequestingFreshMechanics() = runBlocking {
        withVersion34Database { connection ->
            Room34To35Migration.migrate(connection)

            connection.prepare(
                "SELECT name, blockers, language, mechanics FROM monumentEntity"
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals("Airfield", statement.getText(0))
                assertEquals("[]", statement.getText(1))
                assertEquals("ENGLISH", statement.getText(2))
                assertTrue(statement.isNull(3))
                assertFalse(statement.step())
            }
            connection.prepare("SELECT sync_state FROM monumentSyncEntity").use { statement ->
                assertTrue(statement.step())
                assertEquals("PENDING", statement.getText(0))
            }
            connection.prepare("PRAGMA index_list(monumentEntity)").use { statement ->
                val names = buildList {
                    while (statement.step()) add(statement.getText(1))
                }
                assertTrue("monumentEntity_language_type_index" in names)
            }
        }
    }

    @Test
    fun mechanicsColumnIsNullableTextAndPreservesPrimaryKey() = runBlocking {
        withVersion34Database { connection ->
            Room34To35Migration.migrate(connection)

            connection.prepare("PRAGMA table_info(monumentEntity)").use { statement ->
                var foundMechanics = false
                val primaryKey = mutableListOf<String>()
                while (statement.step()) {
                    if (statement.getLong(5) > 0) primaryKey += statement.getText(1)
                    if (statement.getText(1) == "mechanics") {
                        foundMechanics = true
                        assertEquals("TEXT", statement.getText(2))
                        assertEquals(0L, statement.getLong(3))
                        assertTrue(statement.isNull(4))
                    }
                }
                assertTrue(foundMechanics)
                assertEquals(listOf("slug"), primaryKey)
            }
        }
    }

    @Test
    fun safelyMigratesBeforeAnyMonumentsHaveSynced() = runBlocking {
        withVersion34Database { connection ->
            connection.execSQL("DELETE FROM monumentEntity")
            connection.execSQL("DELETE FROM monumentSyncEntity")
            Room34To35Migration.migrate(connection)

            connection.prepare("SELECT COUNT(*) FROM monumentEntity").use { statement ->
                assertTrue(statement.step())
                assertEquals(0L, statement.getLong(0))
            }
        }
    }

    @Test
    fun itemDetailsUseIndependentLanguageKeysAndRetainTheMostRecentlyOpenedPages() = runBlocking {
        withVersion34Database { connection ->
            Room34To35Migration.migrate(connection)
            for (id in 1..101) {
                connection.prepare(
                    "INSERT INTO itemDetailsEntity VALUES (?, 'ENGLISH', '{}', 1, ?)"
                ).use { statement ->
                    statement.bindLong(1, id.toLong())
                    statement.bindLong(2, id.toLong())
                    statement.step()
                }
            }
            connection.execSQL(
                "INSERT INTO itemDetailsEntity VALUES (1, 'GERMAN', '{}', 1, 102)"
            )
            connection.execSQL(
                "UPDATE itemDetailsEntity SET last_accessed_at = 200 " +
                    "WHERE item_id = 1 AND language = 'ENGLISH'"
            )

            // Exercise the production DAO statement, including its composite-key exclusion.
            connection.prepare(PRUNE_ITEM_DETAILS_SQL).use { statement ->
                statement.bindLong(1, 100)
                statement.step()
            }

            connection.prepare("SELECT COUNT(*) FROM itemDetailsEntity").use { statement ->
                assertTrue(statement.step())
                assertEquals(100L, statement.getLong(0))
            }
            connection.prepare(
                "SELECT language FROM itemDetailsEntity WHERE item_id = 1 ORDER BY language"
            ).use { statement ->
                val languages = buildList {
                    while (statement.step()) add(statement.getText(0))
                }
                assertEquals(listOf("ENGLISH", "GERMAN"), languages)
            }
            connection.prepare(
                "SELECT COUNT(*) FROM itemDetailsEntity WHERE item_id IN (2, 3)"
            ).use { statement ->
                assertTrue(statement.step())
                assertEquals(0L, statement.getLong(0))
            }
        }
    }

    @Test
    fun createsTheExpectedItemCachePrimaryKeyAndAccessIndex() = runBlocking {
        withVersion34Database { connection ->
            Room34To35Migration.migrate(connection)
            connection.prepare("PRAGMA table_info(itemDetailsEntity)").use { statement ->
                val keys = buildList {
                    while (statement.step()) {
                        assertEquals(1L, statement.getLong(3), "cache columns are required")
                        if (statement.getLong(5) > 0) add(statement.getText(1))
                    }
                }
                assertEquals(listOf("item_id", "language"), keys)
            }
            connection.prepare("PRAGMA index_list(itemDetailsEntity)").use { statement ->
                val names = buildList {
                    while (statement.step()) add(statement.getText(1))
                }
                assertTrue("itemDetailsEntity_access_index" in names)
            }
        }
    }

    private inline fun withVersion34Database(block: (SQLiteConnection) -> Unit) {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.execSQL(
                """
                CREATE TABLE monumentEntity (
                    slug TEXT NOT NULL PRIMARY KEY, name TEXT, type TEXT, language TEXT,
                    iconUrl TEXT, mapUrls TEXT, attributes TEXT, spawns TEXT,
                    cctv_cameras TEXT, usable_entities TEXT, blockers TEXT, npcs TEXT,
                    vending_machines TEXT, renting TEXT, mining TEXT, puzzles TEXT
                )
                """.trimIndent()
            )
            connection.execSQL(
                "CREATE INDEX monumentEntity_language_type_index ON monumentEntity(language, type)"
            )
            connection.execSQL(
                """
                INSERT INTO monumentEntity(slug, name, type, language, blockers)
                VALUES ('airfield', 'Airfield', 'Large', 'ENGLISH', '[]')
                """.trimIndent()
            )
            connection.execSQL(
                "CREATE TABLE monumentSyncEntity(id TEXT NOT NULL PRIMARY KEY, sync_state TEXT)"
            )
            connection.execSQL("INSERT INTO monumentSyncEntity VALUES ('default', 'DONE')")
            block(connection)
        } finally {
            connection.close()
        }
    }
}
