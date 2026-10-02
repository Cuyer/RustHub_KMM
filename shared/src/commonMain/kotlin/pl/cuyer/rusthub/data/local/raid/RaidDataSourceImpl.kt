@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.cuyer.rusthub.data.local.raid

import database.RaidEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toRaid
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class RaidDataSourceImpl(
    db: RustHubDatabase,
) : RaidDataSource, Queries(db) {
    private val raidDao = db.raidDao()

    override fun observeRaids(): Flow<List<Raid>> {
        return raidDao.observe()
            .map { list -> list.map { it.toRaid() } }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun upsertRaid(raid: Raid) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                raidDao.upsert(raid.toEntity())
            }
        }
    }

    override suspend fun replaceRaids(raids: List<Raid>) {
        withContext(Dispatchers.IO) {
            try {
                writeTransaction {
                    raidDao.clear()
                    raids.forEach { raidDao.upsert(it.toEntity()) }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                // Recovery must retry if the authoritative snapshot did not reach disk.
                throw e
            }
        }
    }

    override suspend fun deleteRaid(id: String) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                raidDao.delete(id = id)
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                raidDao.clear()
            }
        }
    }
}

private fun Raid.toEntity(): RaidEntity {
    return RaidEntity(
        id = id,
        name = name,
        // Absolute instant, not wall-clock text. The old zone-less form was re-resolved against
        // whatever zone the phone was in at read time, so a raid meant a different moment after
        // travelling and the boot-armed alarm could fire hours off.
        dateTime = dateTime.toInstant(TimeZone.currentSystemDefault()).toString(),
        steamIds = steamIds.joinToString(","),
        description = description,
        raidStartReminderEnabled = if (raidStartReminderEnabled) 1L else 0L,
        presenceOfflineToOnlineEnabled = if (presenceOfflineToOnlineEnabled) 1L else 0L,
        presenceOnlineToOfflineEnabled = if (presenceOnlineToOfflineEnabled) 1L else 0L,
    )
}
