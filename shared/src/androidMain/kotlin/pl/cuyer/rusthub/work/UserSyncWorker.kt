package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.UserSyncWork
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.user.UserRepository

/** WorkManager host for [UserSyncWork]; iOS runs the same work in its own queue. */
class UserSyncWorker(
    appContext: Context,
    params: WorkerParameters,
    repository: UserRepository,
    authDataSource: AuthDataSource,
) : CoroutineWorker(appContext, params) {

    private val work = UserSyncWork(repository, authDataSource)

    override suspend fun doWork(): Result = work.run().toWorkerResult()
}
