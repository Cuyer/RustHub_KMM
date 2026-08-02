package pl.cuyer.rusthub.domain.repository.steam

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ServerPlayerRoster
import pl.cuyer.rusthub.domain.model.SteamPlayerSearchResponse
import pl.cuyer.rusthub.domain.model.SteamUser

interface SteamRepository {
    fun searchUsers(queries: List<String>): Flow<Result<List<SteamUser>>>

    fun searchUsersWithResults(queries: List<String>): Flow<Result<SteamPlayerSearchResponse>>

    fun getServerPlayers(serverId: Long): Flow<Result<ServerPlayerRoster>>
}
