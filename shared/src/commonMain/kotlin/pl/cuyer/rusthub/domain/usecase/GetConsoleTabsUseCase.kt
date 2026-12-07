package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

/** Which optional console segments the backend has data for; asked once per list. */
class GetConsoleTabsUseCase(
    private val repository: ConsoleServerRepository,
) {
    operator fun invoke(): Flow<Result<ConsoleTabs>> = repository.getConsoleTabs()
}
