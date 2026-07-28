package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.firstOrNull
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.config.AppLimitsRepository
import pl.cuyer.rusthub.domain.repository.user.UserPreferencesRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

/**
 * Refreshes the cached free-plan limits from the API.
 *
 * Best-effort: on failure the previously cached values (or the compiled
 * fallbacks) stay in use, because showing a slightly stale number beats showing
 * nothing on the paywall.
 */
class RefreshAppLimitsUseCase(
    private val repository: AppLimitsRepository,
    private val preferences: UserPreferencesRepository,
) {
    suspend operator fun invoke() {
        runCatching {
            when (val result = repository.getLimits().firstOrNull()) {
                is Result.Success -> preferences.setLimits(result.data)
                else -> Unit
            }
        }.onFailure { it.rethrowIfCancellation() }
    }
}
