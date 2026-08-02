package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceRepository
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceResult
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
    ): Flow<Result<SteamPresenceResult>> {
        return repository.getPresence(
            steamIds = steamIds,
            fromEpochSeconds = fromEpochSeconds,
            toEpochSeconds = toEpochSeconds,
        ).map { result ->
            if (result is Result.Success) {
                dataSource.upsertPresence(result.data.entries)
                // The prune deletes by sample time (`hour_epoch`), but the requested window is
                // anchored to the raid's own date, not to now. Clamping to the window just written
                // stops a fetch for an older raid from deleting its own rows microseconds later.
                dataSource.pruneOlderThan(
                    minOf(
                        Clock.System.now().epochSeconds - PRUNE_WINDOW_SECONDS,
                        fromEpochSeconds,
                    )
                )
            }
            result
        }
    }

    private companion object {
        /** Matches the server's own 30-day sample retention, so the two stop fighting. */
        const val PRUNE_WINDOW_SECONDS: Long = 30L * 24L * 3600L
    }
}
