package pl.cuyer.rusthub.domain.repository.steam

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.SteamUser

interface SteamUserDataSource {
    fun observeUsers(steamIds: List<String>): Flow<List<SteamUser>>

    suspend fun upsertUsers(users: List<SteamUser>)

    suspend fun pruneOlderThan(thresholdEpochSeconds: Long)

    /** Drops every cached persona; used on local teardown. */
    suspend fun clear()
}
