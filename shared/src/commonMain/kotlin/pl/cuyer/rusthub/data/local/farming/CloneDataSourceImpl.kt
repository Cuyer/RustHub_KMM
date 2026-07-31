package pl.cuyer.rusthub.data.local.farming

import database.CloneEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class CloneDataSourceImpl(
    db: RustHubDatabase,
) : CloneDataSource, Queries(db) {
    private val cloneDao = db.cloneDao()

    override fun observeClones(): Flow<List<CloneEntry>> {
        return cloneDao.observe()
            .map { list -> list.mapNotNull { it.toCloneEntry() } }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun upsert(clone: CloneEntry) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                cloneDao.upsert(clone.toEntity())
            }
        }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                cloneDao.delete(id = id)
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) { safeExecuteAsync { cloneDao.clear() } }
    }
}

private fun CloneEntry.toEntity(): CloneEntity {
    return CloneEntity(
        id = id,
        genes = genome.symbols,
        label = label,
        quantity = quantity.toLong(),
        source = source.name,
        created_at = createdAt,
    )
}

/**
 * Returns `null` for a row the domain model cannot represent so a single
 * corrupt entry drops out of the library instead of killing the whole flow —
 * `CloneEntry` rejects a quantity below 1 and `Genome` rejects anything that is
 * not six valid gene letters.
 */
private fun CloneEntity.toCloneEntry(): CloneEntry? {
    val parsedGenome = Genome.parseOrNull(genes) ?: return null
    val storedSource = source
    return CloneEntry(
        id = id,
        genome = parsedGenome,
        label = label,
        quantity = quantity.toInt().coerceIn(1, CloneEntry.MAX_QUANTITY),
        source = CloneSource.entries.firstOrNull { it.name == storedSource }
            ?: CloneSource.MANUAL,
        createdAt = created_at,
    )
}
