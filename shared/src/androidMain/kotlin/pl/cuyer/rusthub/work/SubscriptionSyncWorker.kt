package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.SubscriptionSyncWork
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository

/** WorkManager host for [SubscriptionSyncWork]; iOS runs the same work in its own queue. */
class SubscriptionSyncWorker(
    appContext: Context,
    params: WorkerParameters,
    repository: SubscriptionRepository,
    syncDataSource: SubscriptionSyncDataSource,
    serverDataSource: ServerDataSource,
    cacheDataSource: ServerQueryCacheDataSource,
) : CoroutineWorker(appContext, params) {

    private val work = SubscriptionSyncWork(
        repository,
        syncDataSource,
        serverDataSource,
        cacheDataSource,
    )

    override suspend fun doWork(): Result = work.run().toWorkerResult()
}
