package pl.cuyer.rusthub.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler.Companion.EDIT_DELAY_SECONDS
import pl.cuyer.rusthub.work.ElectricityPlanSyncWorker
import java.util.concurrent.TimeUnit

class AndroidElectricityPlanSyncScheduler(
    private val context: Context,
) : ElectricityPlanSyncScheduler {
    override fun schedule() = enqueue(delaySeconds = EDIT_DELAY_SECONDS)

    override fun syncNow() = enqueue(delaySeconds = 0)

    override fun cancel() {
        WorkManagerGuard.getInstance(context)?.cancelUniqueWork(WORK_NAME)
    }

    private fun enqueue(delaySeconds: Long) {
        val request = OneTimeWorkRequestBuilder<ElectricityPlanSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManagerGuard.getInstance(context)?.enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private companion object {
        const val WORK_NAME = "electricity_plan_sync"
    }
}
