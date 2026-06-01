package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.MessagingTokenManager

class TokenRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
    private val tokenManager: MessagingTokenManager,
    private val authDataSource: AuthDataSource,
) : CoroutineWorker(appContext, params) {
    companion object {
        const val WORK_NAME = "token_refresh"
        const val RETRY_WORK_NAME = "token_refresh_retry"
    }

    override suspend fun doWork(): Result {
        return try {
            if (authDataSource.getUserOnce() == null) {
                Result.success()
            } else if (tokenManager.currentToken() != null) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            Result.retry()
        }
    }
}
