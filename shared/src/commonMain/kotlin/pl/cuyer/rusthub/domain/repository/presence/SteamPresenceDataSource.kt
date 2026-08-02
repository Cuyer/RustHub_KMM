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

    suspend fun upsertPresence(entries: List<SteamPresenceEntry>)

    suspend fun pruneOlderThan(thresholdEpochSeconds: Long)

    /** Drops every cached sample; used on local teardown. */
    suspend fun clear()
}
