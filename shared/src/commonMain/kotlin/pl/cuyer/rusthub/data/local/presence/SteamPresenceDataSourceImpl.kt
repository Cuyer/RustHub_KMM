package pl.cuyer.rusthub.data.local.presence

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import database.RaidPresenceAlertStateEntity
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

    override fun observePresence(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<List<SteamPresenceEntry>> {
        return queries.selectPresenceRange(
            steam_id = steamId,
            from_epoch = fromEpochSeconds,
            to_epoch = toEpochSeconds,
        )
            .asFlow()
            .mapToList(Dispatchers.IO)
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
        safeQuery(emptyList()) {
            queries.selectPresenceRange(
                steam_id = steamId,
                from_epoch = fromEpochSeconds,
                to_epoch = toEpochSeconds,
            ).executeAsList().map { it.toDomain() }
        }
    }

    override suspend fun getLatestPresence(steamId: String): SteamPresenceEntry? =
        withContext(Dispatchers.IO) {
            safeQuery(null) {
                queries.getLatestPresence(steam_id = steamId)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun getRaidPresenceAlertAvailability(
        raidId: String,
        steamId: String,
    ): Int? = withContext(Dispatchers.IO) {
        safeQuery(null) {
            queries.getRaidPresenceAlertState(
                raid_id = raidId,
                steam_id = steamId,
            ).executeAsOneOrNull()?.toDomainAvailability()
        }
    }

    override suspend fun upsertRaidPresenceAlertAvailability(
        raidId: String,
        steamId: String,
        availability: Int,
        recordedAtEpochSeconds: Long,
    ) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.upsertRaidPresenceAlertState(
                    raid_id = raidId,
                    steam_id = steamId,
                    availability = availability.toLong(),
                    recorded_at = recordedAtEpochSeconds,
                )
            }
        }
    }

    override suspend fun recordPresence(
        steamId: String,
        personaState: Int,
        recordedAtEpochSeconds: Long,
    ) {
        withContext(Dispatchers.IO) {
            safeExecute {
                val hourEpoch = (recordedAtEpochSeconds / 3600L) * 3600L
                queries.upsertSteamPresence(
                    steam_id = steamId,
                    hour_epoch = hourEpoch,
                    persona_state = personaState.toLong(),
                    recorded_at = recordedAtEpochSeconds,
                )
            }
        }
    }

    override suspend fun pruneOlderThan(thresholdEpochSeconds: Long) {
        withContext(Dispatchers.IO) {
            safeExecute {
                queries.pruneSteamPresenceOlderThan(threshold_epoch = thresholdEpochSeconds)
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

    private fun RaidPresenceAlertStateEntity.toDomainAvailability(): Int = availability.toInt()
}
