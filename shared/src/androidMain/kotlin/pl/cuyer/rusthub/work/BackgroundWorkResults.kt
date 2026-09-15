package pl.cuyer.rusthub.work

import androidx.work.ListenableWorker
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkResult

/** How a shared [BackgroundWorkResult] reads to WorkManager. */
internal fun BackgroundWorkResult.toWorkerResult(): ListenableWorker.Result = when (this) {
    BackgroundWorkResult.SUCCESS -> ListenableWorker.Result.success()
    BackgroundWorkResult.RETRY -> ListenableWorker.Result.retry()
}
