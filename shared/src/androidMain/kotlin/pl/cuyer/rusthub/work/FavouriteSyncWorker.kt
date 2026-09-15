package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.FavouriteSyncWork
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource

/** WorkManager host for [FavouriteSyncWork]; iOS runs the same work in its own queue. */
class FavouriteSyncWorker(
    appContext: Context,
    params: WorkerParameters,
    repository: FavouriteRepository,
    syncDataSource: FavouriteSyncDataSource,
    serverDataSource: ServerDataSource,
    cacheDataSource: ServerQueryCacheDataSource,
) : CoroutineWorker(appContext, params) {

    private val work = FavouriteSyncWork(
        repository,
        syncDataSource,
        serverDataSource,
        cacheDataSource,
    )

    override suspend fun doWork(): Result = work.run().toWorkerResult()
}
