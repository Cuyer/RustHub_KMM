package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.data.sync.background.ElectricityPlanSyncWork

/** WorkManager host for [ElectricityPlanSyncWork]; iOS runs the same work in its own queue. */
class ElectricityPlanSyncWorker(
    appContext: Context,
    params: WorkerParameters,
    private val work: ElectricityPlanSyncWork,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = work.run().toWorkerResult()
}
