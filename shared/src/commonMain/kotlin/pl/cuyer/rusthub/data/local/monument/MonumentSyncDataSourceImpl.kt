package pl.cuyer.rusthub.data.local.monument

import database.MonumentSyncEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.Constants
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

class MonumentSyncDataSourceImpl(db: RustHubDatabase) : MonumentSyncDataSource, Queries(db) {
    private val monumentSyncDao = db.monumentSyncDao()

    override suspend fun setState(state: MonumentSyncState) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                monumentSyncDao.upsert(
                    MonumentSyncEntity(
                        id = Constants.DEFAULT_KEY,
                        sync_state = state.name,
                    )
                )
            }
        }
    }

    override fun observeState(): Flow<MonumentSyncState?> {
        return monumentSyncDao.observe(Constants.DEFAULT_KEY)
            .map { it?.sync_state?.let { value -> MonumentSyncState.valueOf(value) } }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun clearState() {
        withContext(Dispatchers.IO) { safeExecuteAsync { monumentSyncDao.clear() } }
    }
}
