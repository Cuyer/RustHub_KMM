package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.MonumentsSyncWork
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource

/** WorkManager host for [MonumentsSyncWork]; iOS runs the same work in its own queue. */
class MonumentsWorker(
    appContext: Context,
    params: WorkerParameters,
    repository: MonumentRepository,
    dataSource: MonumentDataSource,
    syncDataSource: MonumentSyncDataSource,
    authDataSource: AuthDataSource,
) : CoroutineWorker(appContext, params) {

    private val work = MonumentsSyncWork(repository, dataSource, syncDataSource, authDataSource)

    override suspend fun doWork(): Result = work.run().toWorkerResult()
}
