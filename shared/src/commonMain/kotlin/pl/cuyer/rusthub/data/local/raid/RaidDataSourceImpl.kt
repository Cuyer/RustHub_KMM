package pl.cuyer.rusthub.data.local.raid

import database.RaidEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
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

    override suspend fun upsertRaids(raids: List<Raid>) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val existingNotificationSettings = raidDao.getAll()
                    .associateBy(
                        keySelector = { it.id },
                        valueTransform = {
                            RaidNotificationSettings(
                                raidStartReminderEnabled = it.raidStartReminderEnabled == 1L,
                                presenceOfflineToOnlineEnabled =
                                    it.presenceOfflineToOnlineEnabled == 1L,
                                presenceOnlineToOfflineEnabled =
                                    it.presenceOnlineToOfflineEnabled == 1L,
                            )
                        }
                    )
                writeTransaction {
                    raids.forEach { raid ->
                        val mergedRaid = existingNotificationSettings[raid.id]
                            ?.let { settings ->
                                raid.copy(
                                    raidStartReminderEnabled =
                                        settings.raidStartReminderEnabled,
                                    presenceOfflineToOnlineEnabled =
                                        settings.presenceOfflineToOnlineEnabled,
                                    presenceOnlineToOfflineEnabled =
                                        settings.presenceOnlineToOfflineEnabled,
                                )
                            } ?: raid
                        raidDao.upsert(mergedRaid.toEntity())
                    }
                }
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
}

private fun Raid.toEntity(): RaidEntity {
    return RaidEntity(
        id = id,
        name = name,
        dateTime = dateTime.toString(),
        steamIds = steamIds.joinToString(","),
        description = description,
        raidStartReminderEnabled = if (raidStartReminderEnabled) 1L else 0L,
        presenceOfflineToOnlineEnabled = if (presenceOfflineToOnlineEnabled) 1L else 0L,
        presenceOnlineToOfflineEnabled = if (presenceOnlineToOfflineEnabled) 1L else 0L,
    )
}

private data class RaidNotificationSettings(
    val raidStartReminderEnabled: Boolean,
    val presenceOfflineToOnlineEnabled: Boolean,
    val presenceOnlineToOfflineEnabled: Boolean,
)
