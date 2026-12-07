package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * Which optional console segments the backend has data for: the stored answer first, so the
 * segment is there offline, then the backend's, which is stored for next time. A failed request
 * leaves the stored answer standing.
 */
class GetConsoleTabsUseCase(
    private val repository: ConsoleServerRepository,
    private val preferences: UserPreferencesRepository,
) {
    operator fun invoke(): Flow<ConsoleTabs> = flow {
        val stored = preferences.userPreferences.first()
        emit(ConsoleTabs(wipingSoon = stored.consoleWipingSoon, recommended = stored.consoleRecommended))
        val fresh = runCatching { repository.getConsoleTabs().firstOrNull() }
            .onFailure { it.rethrowIfCancellation() }
            .getOrNull()
        if (fresh !is Result.Success) return@flow
        // Best-effort, like the cached limits: the fresh answer still shows if the write fails.
        runCatching {
            preferences.setConsoleWipingSoon(fresh.data.wipingSoon)
            preferences.setConsoleRecommended(fresh.data.recommended)
        }.onFailure { it.rethrowIfCancellation() }
        emit(fresh.data)
    }
}
