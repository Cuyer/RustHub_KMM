package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource

class ObserveSteamPresenceUseCase(
    private val dataSource: SteamPresenceDataSource,
) {
    operator fun invoke(
        steamId: String,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<List<SteamPresenceEntry>> = dataSource.observePresence(
        steamId = steamId,
        fromEpochSeconds = fromEpochSeconds,
        toEpochSeconds = toEpochSeconds,
    )
}

