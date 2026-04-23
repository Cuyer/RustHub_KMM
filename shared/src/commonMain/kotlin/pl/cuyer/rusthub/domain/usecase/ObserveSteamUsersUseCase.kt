package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamUserDataSource

class ObserveSteamUsersUseCase(
    private val dataSource: SteamUserDataSource,
) {
    operator fun invoke(steamIds: List<String>): Flow<List<SteamUser>> =
        dataSource.observeUsers(steamIds)
}
