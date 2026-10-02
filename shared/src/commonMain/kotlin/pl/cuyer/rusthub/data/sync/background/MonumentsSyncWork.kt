package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.util.getCurrentAppLanguage

/**
 * Downloads the monument catalogue for the app language and marks the sync
 * [MonumentSyncState.DONE]. A failure leaves the state PENDING for the host to
 * retry, so the Monuments tab keeps its loading state rather than claiming
 * there are no monuments.
 */
class MonumentsSyncWork(
    private val repository: MonumentRepository,
    private val dataSource: MonumentDataSource,
    private val syncDataSource: MonumentSyncDataSource,
    private val authDataSource: AuthDataSource,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult {
        if (authDataSource.getUserOnce() == null) {
            syncDataSource.setState(MonumentSyncState.DONE)
            return BackgroundWorkResult.SUCCESS
        }
        // Pin the language in the request URL so the response is edge-cacheable.
        // Polish maps to English (no Polish translations exist), matching
        // GetPagedMonumentsUseCase and the item sync coordinator, so the fetched
        // language agrees with what the local paging source later queries and the
        // Polish/English caches don't split.
        val language = getCurrentAppLanguage().let {
            if (it == Language.POLISH) Language.ENGLISH else it
        }
        var workResult = BackgroundWorkResult.SUCCESS
        repository.getMonuments(language).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    if (dataSource.upsertMonuments(result.data)) {
                        syncDataSource.setState(MonumentSyncState.DONE)
                        workResult = BackgroundWorkResult.SUCCESS
                    } else {
                        workResult = BackgroundWorkResult.RETRY
                    }
                }
                is Result.Error -> {
                    workResult = BackgroundWorkResult.RETRY
                }
            }
        }
        return workResult
    }

    /** A sync the process died in the middle of leaves PENDING stored and nothing queued. */
    override suspend fun hasPendingWork(): Boolean =
        syncDataSource.observeState().first() == MonumentSyncState.PENDING
}
