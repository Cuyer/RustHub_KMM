package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

class RecordConsoleJoinIntentUseCase(
    private val repository: ConsoleServerRepository,
) {
    operator fun invoke(hashId: String): Flow<Result<Unit>> =
        repository.recordConsoleJoinIntent(hashId)
}
