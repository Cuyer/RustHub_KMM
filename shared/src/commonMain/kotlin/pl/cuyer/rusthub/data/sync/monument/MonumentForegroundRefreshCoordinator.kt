package pl.cuyer.rusthub.data.sync.monument

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.util.KeyedSingleFlightRunner
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Revalidates the Room catalogue on foreground visits, independently of the weekly worker.
 * Successful refreshes are shared by list/detail views for an hour per content language.
 * Process restart intentionally revalidates again; neither failures nor offline visits make
 * stale data fresh. Existing rows stay visible throughout the request; only a completed
 * refresh settles a pending initial/background sync.
 */
@OptIn(ExperimentalTime::class)
class MonumentForegroundRefreshCoordinator(
    private val repository: MonumentRepository,
    private val dataSource: MonumentDataSource,
    private val isConnected: Flow<Boolean>,
    private val syncDataSource: MonumentSyncDataSource,
    private val now: () -> Instant = { Clock.System.now() },
) {
    private val runner = KeyedSingleFlightRunner<Boolean>()
    private val lastSuccess = MutableStateFlow<Map<Language, Instant>>(emptyMap())

    suspend fun refreshIfStale(language: Language): Boolean {
        val contentLanguage = if (language == Language.POLISH) Language.ENGLISH else language
        return runner.run(contentLanguage.name) {
            val age = lastSuccess.value[contentLanguage]?.let { now() - it }
            // Room keys monuments by slug, so a different translation can replace these rows.
            if (age != null && age >= kotlin.time.Duration.ZERO && age < 1.hours &&
                !dataSource.isEmpty(contentLanguage)
            ) {
                return@run false
            }

            val offline = withTimeoutOrNull(500L) {
                isConnected.catch { error ->
                    error.rethrowIfCancellation()
                    emit(true)
                }.firstOrNull()
            } == false
            if (offline) return@run false

            try {
                when (val result = repository.getMonuments(contentLanguage).firstOrNull()) {
                    is Result.Success -> {
                        if (!dataSource.upsertMonuments(result.data)) return@run false
                        syncDataSource.setState(MonumentSyncState.DONE)
                        lastSuccess.update { it + (contentLanguage to now()) }
                        true
                    }
                    is Result.Error, null -> false
                }
            } catch (error: Exception) {
                error.rethrowIfCancellation()
                false
            }
        }
    }
}
