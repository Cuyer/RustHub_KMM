package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.common.Result as DomainResult

/**
 * iOS monument sync runs INLINE, mirroring Android's expedited
 * [pl.cuyer.rusthub.work.MonumentsWorker] rather than BGTaskScheduler: the
 * previous implementation submitted a BGProcessingTask that no handler was
 * registered for and Info.plist did not permit, so the Monuments tab stayed
 * "No monuments available" forever — iOS runs background tasks at its own
 * discretion even when they are wired, which is the wrong contract for a
 * user-visible refresh. Periodic re-sync (Android's 7-day WorkManager job)
 * intentionally has no iOS counterpart yet; every startNow() call from
 * startup or the refresh action re-fetches instead.
 */
actual class MonumentsScheduler(
    private val repository: MonumentRepository,
    private val dataSource: MonumentDataSource,
    private val syncDataSource: MonumentSyncDataSource,
    private val authDataSource: AuthDataSource,
) {
    // Main-dispatcher scope so the `running` guard needs no atomics; the
    // repository and DAO suspend off the main thread themselves.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var running = false

    actual fun schedule() {
        // No periodic background story on iOS; startup's startNow() covers it.
    }

    actual fun startNow() {
        scope.launch {
            if (running) return@launch
            running = true
            try {
                runSync()
            } catch (throwable: Throwable) {
                CrashReporter.recordException(throwable)
                syncDataSource.setState(MonumentSyncState.DONE)
            } finally {
                running = false
            }
        }
    }

    private suspend fun runSync() {
        if (authDataSource.getUserOnce() == null) {
            syncDataSource.setState(MonumentSyncState.DONE)
            return
        }
        // Polish maps to English (no Polish catalog), matching
        // GetPagedMonumentsUseCase so the fetched language agrees with what
        // the local paging source queries.
        val language = getCurrentAppLanguage().let {
            if (it == Language.POLISH) Language.ENGLISH else it
        }
        repository.getMonuments(language).collectLatest { result ->
            when (result) {
                is DomainResult.Success -> {
                    dataSource.upsertMonuments(result.data)
                    syncDataSource.setState(MonumentSyncState.DONE)
                }
                is DomainResult.Error -> {
                    // No retry machinery inline; DONE un-sticks the spinner and
                    // the empty state's Refresh re-invokes startNow().
                    syncDataSource.setState(MonumentSyncState.DONE)
                }
            }
        }
    }
}
