package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository

/**
 * Searches for Steam users through the RustHub backend.
 */
class SearchSteamUserUseCase(
    private val steamRepository: SteamRepository,
) {
    operator fun invoke(queries: List<String>): Flow<Result<List<SteamUser>>> =
        steamRepository.searchUsers(queries)
}
