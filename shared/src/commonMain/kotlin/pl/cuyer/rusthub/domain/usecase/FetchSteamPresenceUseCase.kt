package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class FetchSteamPresenceUseCase(
    private val repository: SteamPresenceRepository,
    private val dataSource: SteamPresenceDataSource,
) {
    @OptIn(ExperimentalTime::class)
    operator fun invoke(
        steamIds: List<String>,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<Result<List<SteamPresenceEntry>>> {
        return repository.getPresence(
            steamIds = steamIds,
            fromEpochSeconds = fromEpochSeconds,
            toEpochSeconds = toEpochSeconds,
        ).map { result ->
            if (result is Result.Success) {
                dataSource.upsertPresence(result.data)
                dataSource.pruneOlderThan(Clock.System.now().epochSeconds - PRUNE_WINDOW_SECONDS)
            }
            result
        }
    }

    private companion object {
        const val PRUNE_WINDOW_SECONDS: Long = 7L * 24L * 3600L
    }
}
