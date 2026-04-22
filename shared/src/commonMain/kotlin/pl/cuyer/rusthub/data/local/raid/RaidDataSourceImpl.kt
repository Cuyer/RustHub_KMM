package pl.cuyer.rusthub.data.local.raid

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.data.local.mapper.toRaid
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class RaidDataSourceImpl(
    db: RustHubDatabase,
) : RaidDataSource, Queries(db) {

    override fun observeRaids(): Flow<List<Raid>> {
        return queries.getRaids()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { list -> list.map { it.toRaid() } }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun upsertRaid(raid: Raid) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.upsertRaid(
                    id = raid.id,
                    name = raid.name,
                    dateTime = raid.dateTime.toString(),
                    steamIds = raid.steamIds.joinToString(","),
                    description = raid.description,
                    raidStartReminderEnabled = if (raid.raidStartReminderEnabled) 1L else 0L,
                    presenceOfflineToOnlineEnabled = if (raid.presenceOfflineToOnlineEnabled) 1L else 0L,
                    presenceOnlineToOfflineEnabled = if (raid.presenceOnlineToOfflineEnabled) 1L else 0L,
                )
            }
        }
    }

    override suspend fun upsertRaids(raids: List<Raid>) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val existingNotificationSettings = queries.getRaids()
                    .executeAsList()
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
                queries.transaction {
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
                        queries.upsertRaid(
                            id = mergedRaid.id,
                            name = mergedRaid.name,
                            dateTime = mergedRaid.dateTime.toString(),
                            steamIds = mergedRaid.steamIds.joinToString(","),
                            description = mergedRaid.description,
                            raidStartReminderEnabled =
                                if (mergedRaid.raidStartReminderEnabled) 1L else 0L,
                            presenceOfflineToOnlineEnabled =
                                if (mergedRaid.presenceOfflineToOnlineEnabled) 1L else 0L,
                            presenceOnlineToOfflineEnabled =
                                if (mergedRaid.presenceOnlineToOfflineEnabled) 1L else 0L,
                        )
                    }
                }
            }
        }
    }

    override suspend fun deleteRaid(id: String) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.deleteRaid(id = id)
            }
        }
    }
}

private data class RaidNotificationSettings(
    val raidStartReminderEnabled: Boolean,
    val presenceOfflineToOnlineEnabled: Boolean,
    val presenceOnlineToOfflineEnabled: Boolean,
)
