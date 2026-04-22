package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.util.SteamPresenceScheduler

class SteamPresenceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        SteamPresenceScheduler(applicationContext).cancelPresenceMonitoring()
        return Result.success()
    }
}
