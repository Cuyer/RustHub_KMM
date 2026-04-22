package pl.cuyer.rusthub.domain.repository.presence

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry

interface SteamPresenceDataSource {
    fun observePresence(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<List<SteamPresenceEntry>>

    suspend fun getPresence(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): List<SteamPresenceEntry>

    suspend fun getLatestPresence(steamId: String): SteamPresenceEntry?

    suspend fun getRaidPresenceAlertAvailability(raidId: String, steamId: String): Int?

    suspend fun upsertRaidPresenceAlertAvailability(
        raidId: String,
        steamId: String,
        availability: Int,
        recordedAtEpochSeconds: Long,
    )

    suspend fun recordPresence(
        steamId: String,
        personaState: Int,
        recordedAtEpochSeconds: Long,
    )

    suspend fun pruneOlderThan(thresholdEpochSeconds: Long)
}
