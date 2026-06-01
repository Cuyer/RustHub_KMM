package pl.cuyer.rusthub.data.local.presence

import database.SteamPresenceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class SteamPresenceDataSourceImpl(
    db: RustHubDatabase,
) : SteamPresenceDataSource, Queries(db) {
    private val steamPresenceDao = db.steamPresenceDao()

    override fun observePresence(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<List<SteamPresenceEntry>> {
        return steamPresenceDao.observeRange(
            steamId = steamId,
            fromEpoch = fromEpochSeconds,
            toEpoch = toEpochSeconds,
        )
            .map { list -> list.map { it.toDomain() } }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun getPresence(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): List<SteamPresenceEntry> = withContext(Dispatchers.IO) {
        safeQueryAsync(emptyList()) {
            steamPresenceDao.getRange(
                steamId = steamId,
                fromEpoch = fromEpochSeconds,
                toEpoch = toEpochSeconds,
            ).map { it.toDomain() }
        }
    }

    override suspend fun getLatestPresence(steamId: String): SteamPresenceEntry? =
        withContext(Dispatchers.IO) {
            safeQueryAsync(null) {
                steamPresenceDao.getLatest(steamId)?.toDomain()
            }
        }

    override suspend fun upsertPresence(entries: List<SteamPresenceEntry>) {
        if (entries.isEmpty()) return
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                writeTransaction {
                    entries.forEach { entry ->
                        steamPresenceDao.upsert(
                            SteamPresenceEntity(
                                steam_id = entry.steamId,
                                hour_epoch = entry.hourEpochSeconds,
                                persona_state = entry.personaState.toLong(),
                                recorded_at = entry.recordedAtEpochSeconds,
                            )
                        )
                    }
                }
            }
        }
    }

    override suspend fun pruneOlderThan(thresholdEpochSeconds: Long) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                steamPresenceDao.pruneOlderThan(thresholdEpochSeconds)
            }
        }
    }

    private fun SteamPresenceEntity.toDomain(): SteamPresenceEntry =
        SteamPresenceEntry(
            steamId = steam_id,
            hourEpochSeconds = hour_epoch,
            personaState = persona_state.toInt(),
            recordedAtEpochSeconds = recorded_at,
        )
}
