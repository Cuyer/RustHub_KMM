package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ServerPlayerRoster
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository

class GetServerPlayersUseCase(
    private val repository: SteamRepository,
) {
    operator fun invoke(serverId: Long): Flow<Result<ServerPlayerRoster>> =
        repository.getServerPlayers(serverId)
}
