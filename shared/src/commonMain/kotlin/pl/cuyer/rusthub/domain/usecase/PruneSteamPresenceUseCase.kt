package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource

class PruneSteamPresenceUseCase(
    private val dataSource: SteamPresenceDataSource,
) {
    suspend operator fun invoke(thresholdEpochSeconds: Long) {
        dataSource.pruneOlderThan(thresholdEpochSeconds)
    }
}

