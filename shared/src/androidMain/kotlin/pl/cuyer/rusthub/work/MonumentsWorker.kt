package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.common.Result as DomainResult

class MonumentsWorker(
    appContext: Context,
    params: WorkerParameters,
    private val repository: MonumentRepository,
    private val dataSource: MonumentDataSource,
    private val syncDataSource: MonumentSyncDataSource,
    private val authDataSource: AuthDataSource,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (authDataSource.getUserOnce() == null) {
            syncDataSource.setState(MonumentSyncState.DONE)
            return Result.success()
        }
        // Pin the language in the request URL so the response is edge-cacheable.
        // Polish maps to English (no Polish translations exist), matching
        // GetPagedMonumentsUseCase and the item sync coordinator, so the fetched
        // language agrees with what the local paging source later queries and the
        // Polish/English caches don't split.
        val language = getCurrentAppLanguage().let {
            if (it == Language.POLISH) Language.ENGLISH else it
        }
        var workResult: Result = Result.success()
        repository.getMonuments(language).collectLatest { result ->
            when (result) {
                is DomainResult.Success -> {
                    dataSource.upsertMonuments(result.data)
                    syncDataSource.setState(MonumentSyncState.DONE)
                    workResult = Result.success()
                }
                is DomainResult.Error -> {
                    workResult = Result.retry()
                }
            }
        }
        return workResult
    }
}
