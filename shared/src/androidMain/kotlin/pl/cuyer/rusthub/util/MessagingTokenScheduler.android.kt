package pl.cuyer.rusthub.util

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import pl.cuyer.rusthub.work.TokenRefreshWorker
import java.util.concurrent.TimeUnit

actual class MessagingTokenScheduler(
    private val context: Context
) : MessagingTokenRegistrationScheduler {
    /**
     * Schedule periodic token refresh if no [TokenRefreshWorker] is currently enqueued or running.
     */
    actual override fun schedule() {
        val request = PeriodicWorkRequestBuilder<TokenRefreshWorker>(30, TimeUnit.DAYS)
            .setInitialDelay(30, TimeUnit.DAYS)
            .setConstraints(connectedNetworkConstraint())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            TokenRefreshWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    actual override fun scheduleRetry() {
        val request = OneTimeWorkRequestBuilder<TokenRefreshWorker>()
            .setConstraints(connectedNetworkConstraint())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                RETRY_BACKOFF_SECONDS,
                TimeUnit.SECONDS,
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            TokenRefreshWorker.RETRY_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    private fun connectedNetworkConstraint(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    private companion object {
        const val RETRY_BACKOFF_SECONDS = 30L
    }
}
