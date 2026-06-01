package pl.cuyer.rusthub.util

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.repository.notification.MessagingTokenRepository

actual class MessagingTokenManager actual constructor(
    private val repository: MessagingTokenRepository,
    private val scheduler: MessagingTokenScheduler
) {
    actual suspend fun registerToken(token: String): Boolean {
        return try {
            registerFetchedMessagingToken(token, repository, scheduler)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            scheduler.scheduleRetry()
            false
        }
    }

    /**
     * Returns the current FCM token and ensures the refresh worker is scheduled.
     *
     * The scheduler checks for existing [TokenRefreshWorker] instances so
     * invoking this method repeatedly will not reset the worker's period.
     */
    actual suspend fun currentToken(): String? {
        return try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (registerToken(token)) token else null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            scheduler.scheduleRetry()
            null
        }
    }
}
