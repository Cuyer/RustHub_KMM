package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

class GetConsoleServerDetailsUseCase(
    private val repository: ConsoleServerRepository,
) {
    operator fun invoke(hashId: String): Flow<Result<ConsoleServer>> =
        repository.getConsoleServer(hashId)
}
