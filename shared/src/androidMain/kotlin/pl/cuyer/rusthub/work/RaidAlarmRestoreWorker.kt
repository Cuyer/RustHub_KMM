package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkResult
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork

class RaidAlarmRestoreWorker(
    appContext: Context,
    params: WorkerParameters,
    private val work: RaidReminderWork,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val result = if (inputData.getBoolean(REFRESH_REMOTE, false)) work.run()
            else work.restoreLocal()
        return when (result) {
            BackgroundWorkResult.SUCCESS -> Result.success()
            BackgroundWorkResult.RETRY -> Result.retry()
        }
    }

    companion object {
        const val REFRESH_REMOTE = "refresh_remote"
    }
}
