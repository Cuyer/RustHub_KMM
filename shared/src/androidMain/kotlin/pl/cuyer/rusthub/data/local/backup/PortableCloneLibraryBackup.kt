package pl.cuyer.rusthub.data.local.backup

import android.content.Context
import android.util.AtomicFile
import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import database.CloneEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.local.DatabaseDriverFactory
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.Genome
import java.io.File

/** The genetics library is local-only. Export its rows, never the account/cache database. */
class PortableCloneLibraryBackup(
    context: Context,
    private val openDatabase: () -> RustHubDatabase = { DatabaseDriverFactory(context).create() },
    private val databaseFile: File = DatabaseDriverFactory(context).databasePath(),
) {
    private val snapshot = AtomicFile(File(context.filesDir, SNAPSHOT_PATH))
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun prepare() {
        discardSnapshot()
        if (!databaseFile.isFile) return
        val records = readClones()
        val bytes = json.encodeToString(Snapshot(clones = records)).encodeToByteArray()
        require(bytes.size <= MAX_BYTES) { "Clone library snapshot is too large" }
        snapshot.baseFile.parentFile!!.mkdirs()
        val output = snapshot.startWrite()
        try {
            output.write(bytes)
            snapshot.finishWrite(output)
        } catch (error: Exception) {
            snapshot.failWrite(output)
            throw error
        }
    }

    suspend fun restore() {
        if (!snapshot.baseFile.isFile) return
        require(snapshot.baseFile.length() <= MAX_BYTES) { "Clone library snapshot is too large" }
        val backup = snapshot.openRead().use {
            json.decodeFromString<Snapshot>(it.readBytes().decodeToString())
        }
        require(backup.version == 1 && backup.clones.size <= MAX_ENTRIES)
        // Validate the entire export before changing any destination rows.
        val clones = backup.clones.map { it.toEntity() }
        require(clones.map { it.id }.distinct().size == clones.size)
        val db = openDatabase()
        try {
            db.useWriterConnection { connection ->
                connection.immediateTransaction {
                    clones.forEach { db.cloneDao().upsert(it) }
                }
            }
        } finally { db.close() }
    }

    fun discardSnapshot() = snapshot.delete()

    private fun readClones(): List<Record> {
        // A backup must not migrate or destructively recover the source database. This also
        // works when an upgraded APK is backed up before its first normal app launch.
        return BundledSQLiteDriver().open(databaseFile.absolutePath, SQLITE_OPEN_READONLY).use {
            connection ->
            val exists = connection.prepare(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='cloneEntity'",
            ).use { it.step() }
            if (!exists) return@use emptyList()
            connection.prepare(
                "SELECT id, genes, label, quantity, source, created_at FROM cloneEntity " +
                    "ORDER BY created_at DESC LIMIT ?",
            ).use { statement ->
                statement.bindLong(1, (MAX_ENTRIES + 1).toLong())
                val records = mutableListOf<Record>()
                var rows = 0
                while (statement.step()) {
                    require(++rows <= MAX_ENTRIES) { "Clone library exceeds backup limit" }
                    val genome = Genome.parseOrNull(statement.getText(1)) ?: continue
                    records += Record(
                        statement.getText(0), genome.symbols,
                        if (statement.isNull(2)) null else statement.getText(2),
                        statement.getLong(3).coerceIn(1, CloneEntry.MAX_QUANTITY.toLong()),
                        statement.getText(4), statement.getLong(5),
                    )
                }
                records
            }
        }
    }

    @Serializable
    private data class Snapshot(val version: Int = 1, val clones: List<Record>)

    @Serializable
    private data class Record(
        val id: String,
        val genes: String,
        val label: String?,
        val quantity: Long,
        val source: String,
        val createdAt: Long,
    ) {
        fun toEntity(): CloneEntity {
            require(id.isNotBlank() && quantity in 1..CloneEntry.MAX_QUANTITY.toLong())
            val genome = requireNotNull(Genome.parseOrNull(genes))
            val origin = CloneSource.entries.firstOrNull { it.name == source } ?: CloneSource.MANUAL
            return CloneEntity(id, genome.symbols, label, quantity, origin.name, createdAt)
        }
    }

    companion object {
        const val SNAPSHOT_PATH = "backup/clone_library.json"
        private const val MAX_ENTRIES = 10_000
        private const val MAX_BYTES = 1024 * 1024
    }
}
