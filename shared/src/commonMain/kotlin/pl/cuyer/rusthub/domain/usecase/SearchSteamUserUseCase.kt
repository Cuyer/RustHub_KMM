package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SteamPlayerSearchResponse
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository
import pl.cuyer.rusthub.domain.repository.steam.SteamUserDataSource
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Searches for Steam users through the RustHub backend.
 */
class SearchSteamUserUseCase(
    private val steamRepository: SteamRepository,
    private val dataSource: SteamUserDataSource,
) {
    @OptIn(ExperimentalTime::class)
    operator fun invoke(queries: List<String>): Flow<Result<List<SteamUser>>> =
        steamRepository.searchUsers(queries).map { result ->
            if (result is Result.Success) {
                dataSource.upsertUsers(result.data)
                dataSource.pruneOlderThan(
                    Clock.System.now().epochSeconds - PRUNE_WINDOW_SECONDS
                )
            }
            result
        }

    @OptIn(ExperimentalTime::class)
    fun withResults(queries: List<String>): Flow<Result<SteamPlayerSearchResponse>> =
        steamRepository.searchUsersWithResults(queries).map { result ->
            if (result is Result.Success) {
                dataSource.upsertUsers(result.data.players)
                dataSource.pruneOlderThan(
                    Clock.System.now().epochSeconds - PRUNE_WINDOW_SECONDS
                )
            }
            result
        }

    private companion object {
        const val PRUNE_WINDOW_SECONDS: Long = 30L * 24L * 3600L
    }
}
