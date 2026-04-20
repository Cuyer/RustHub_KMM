package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource

class RecordSteamPresenceUseCase(
    private val dataSource: SteamPresenceDataSource,
) {
    suspend operator fun invoke(
        users: List<SteamUser>,
        recordedAtEpochSeconds: Long,
    ) {
        users.forEach { user ->
            dataSource.recordPresence(
                steamId = user.steamId,
                personaState = user.personaState,
                recordedAtEpochSeconds = recordedAtEpochSeconds,
            )
        }
    }
}

