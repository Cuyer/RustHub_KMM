package pl.cuyer.rusthub.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A database that stopped at legacy SQLDelight version 24 carries the
 * `PRIMARY KEY(id, language)` itemEntity from SQLDelight migration 16. The
 * narrowed `PRIMARY KEY(id)` only landed in SQLDelight 24.sqm (24 -> 25), so
 * anyone who updated straight from a 24-era build to the Room build skipped it.
 *
 * Room's post-migration TableInfo check compares primary key membership, so
 * `language` reporting primaryKeyPosition = 2 failed validation for the whole
 * 24 -> 30 chain, rolled the upgrade back, and re-crashed on every launch.
 */
class LegacyDatabase24ToRoom25MigrationTest {

    @Test
    fun narrowsTheLegacyCompositeItemPrimaryKey() = runBlocking {
        withLegacyVersion24Database { connection ->
            // Guards the fixture: without the composite key this test would
            // pass no matter what the migration does.
            assertEquals(
                listOf("id" to 1, "language" to 2),
                connection.primaryKeyOf("itemEntity"),
                "legacy v24 fixture should carry the composite primary key",
            )

            LegacyDatabase24ToRoom25Migration.migrate(connection)

            assertEquals(
                listOf("id" to 1),
                connection.primaryKeyOf("itemEntity"),
                "itemEntity should be rebuilt with a single-column primary key",
            )
        }
    }

    @Test
    fun keepsEveryItemColumnAndIndexRoomExpects() = runBlocking {
        withLegacyVersion24Database { connection ->
            LegacyDatabase24ToRoom25Migration.migrate(connection)

            assertEquals(
                listOf(
                    "categories" to true,
                    "description" to true,
                    "id" to false,
                    "image" to true,
                    "language" to false,
                    "name" to true,
                    "short_name" to true,
                ),
                connection.columnsOf("itemEntity"),
                "itemEntity columns should match the ItemEntity @Entity declaration",
            )
            assertEquals(
                mapOf(
                    "itemEntity_language_name_index" to listOf("language", "name"),
                    "itemEntity_language_short_name_index" to listOf("language", "short_name"),
                ),
                connection.indicesOf("itemEntity"),
                "both itemEntity indices should survive the rebuild",
            )
        }
    }

    @Test
    fun clearsItemsAndSyncStateSoTheCatalogueRedownloads() = runBlocking {
        withLegacyVersion24Database { connection ->
            connection.execSQL(
                """
                INSERT INTO itemEntity (id, name, short_name, image, categories, language, description)
                VALUES (1, 'Rifle Body', 'riflebody', null, null, 'ENGLISH', null),
                       (1, 'Korpus karabinu', 'riflebody', null, null, 'POLISH', null)
                """.trimIndent()
            )
            connection.execSQL(
                """
                INSERT INTO itemSyncEntity (language, last_success_at, sync_state)
                VALUES ('ENGLISH', '2026-07-01T00:00:00Z', 'SUCCESS')
                """.trimIndent()
            )

            LegacyDatabase24ToRoom25Migration.migrate(connection)

            // The composite key held one row per (id, language); the narrowed
            // key has no room for them, so the rows go and
            // ItemCatalogSyncCoordinator re-downloads on the next open.
            assertEquals(0, connection.countOf("itemEntity"))
            assertEquals(0, connection.countOf("itemSyncEntity"))
        }
    }

    @Test
    fun leavesTheSearchHistoryDeduplicationIntact() = runBlocking {
        withLegacyVersion24Database { connection ->
            LegacyDatabase24ToRoom25Migration.migrate(connection)

            listOf(
                "index_searchQueryEntity_query",
                "index_itemSearchQueryEntity_query",
                "index_monumentSearchQueryEntity_query",
            ).forEach { index ->
                assertTrue(
                    connection.hasIndex(index),
                    "$index should still be created by the migration",
                )
            }
        }
    }

    /**
     * The itemEntity/itemSyncEntity and search-history tables exactly as the
     * SQLDelight schema declared them at version 24 (RusthubDB.sq before
     * 24.sqm narrowed the item primary key). Only the tables this migration
     * touches are needed. `TEXT AS LanguageEntity` is a SQLDelight type
     * annotation, not SQL — the stored column is plain TEXT.
     */
    private inline fun withLegacyVersion24Database(block: (SQLiteConnection) -> Unit) {
        BundledSQLiteDriver().open(":memory:").use { connection ->
            listOf(
                """
                CREATE TABLE searchQueryEntity (
                    id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                    query TEXT NOT NULL UNIQUE,
                    timestamp TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE itemSearchQueryEntity (
                    id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                    query TEXT NOT NULL UNIQUE,
                    timestamp TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE monumentSearchQueryEntity (
                    id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
                    query TEXT NOT NULL UNIQUE,
                    timestamp TEXT NOT NULL
                )
                """,
                """
                CREATE TABLE itemEntity (
                    id INTEGER NOT NULL,
                    name TEXT,
                    short_name TEXT,
                    image TEXT,
                    categories TEXT,
                    language TEXT NOT NULL,
                    description TEXT,
                    PRIMARY KEY(id, language)
                )
                """,
                """
                CREATE TABLE itemSyncEntity (
                    language TEXT NOT NULL PRIMARY KEY,
                    last_success_at TEXT,
                    sync_state TEXT NOT NULL
                )
                """,
                """
                CREATE INDEX itemEntity_language_name_index
                ON itemEntity(language, name COLLATE NOCASE)
                """,
                """
                CREATE INDEX itemEntity_language_short_name_index
                ON itemEntity(language, short_name COLLATE NOCASE)
                """,
            ).forEach { connection.execSQL(it.trimIndent()) }

            block(connection)
        }
    }
}

/** Column name to 1-based position, ordered by position. */
private fun SQLiteConnection.primaryKeyOf(table: String): List<Pair<String, Int>> {
    return prepare("PRAGMA table_info(`$table`)").use { statement ->
        buildList {
            while (statement.step()) {
                val position = statement.getLong(5).toInt()
                if (position > 0) add(statement.getText(1) to position)
            }
        }.sortedBy { it.second }
    }
}

/** Column name to nullability, ordered by name to match Room's TableInfo. */
private fun SQLiteConnection.columnsOf(table: String): List<Pair<String, Boolean>> {
    return prepare("PRAGMA table_info(`$table`)").use { statement ->
        buildList {
            while (statement.step()) {
                add(statement.getText(1) to (statement.getLong(3) == 0L))
            }
        }.sortedBy { it.first }
    }
}

/** Explicitly created indices to their indexed columns, in index order. */
private fun SQLiteConnection.indicesOf(table: String): Map<String, List<String>> {
    val names = prepare("PRAGMA index_list(`$table`)").use { statement ->
        buildList {
            while (statement.step()) {
                if (statement.getText(3) == "c") add(statement.getText(1))
            }
        }
    }
    return names.associateWith { name ->
        prepare("PRAGMA index_xinfo(`$name`)").use { statement ->
            buildList {
                while (statement.step()) {
                    // Negative cid is SQLite's own rowid entry, not an indexed column.
                    if (statement.getLong(1) >= 0) add(statement.getLong(0).toInt() to statement.getText(2))
                }
            }.sortedBy { it.first }.map { it.second }
        }
    }
}

private fun SQLiteConnection.hasIndex(name: String): Boolean {
    return prepare("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = ?").use {
        it.bindText(1, name)
        it.step() && it.getLong(0) > 0L
    }
}

private fun SQLiteConnection.countOf(table: String): Int {
    return prepare("SELECT COUNT(*) FROM `$table`").use { it.step(); it.getLong(0).toInt() }
}
