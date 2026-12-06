package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

class ToggleConsoleFavouriteUseCase(
    private val repository: ConsoleServerRepository,
) {
    operator fun invoke(hashId: String, follow: Boolean): Flow<Result<Unit>> =
        if (follow) {
            repository.addConsoleFavourite(hashId)
        } else {
            repository.removeConsoleFavourite(hashId)
        }
}
