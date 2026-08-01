package pl.cuyer.rusthub.util

import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

actual class MessagingRegistrationManager actual constructor(
    private val repository: MessagingRegistrationRepository,
    private val scheduler: MessagingTokenScheduler
) {
    actual suspend fun registerInstallation(installationId: String): Boolean {
        return try {
            registerFetchedInstallationId(installationId, repository, scheduler)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            scheduler.scheduleRetry()
            false
        }
    }

    /**
     * Returns this app instance's Firebase Installation ID and ensures the
     * refresh worker is scheduled.
     *
     * [FirebaseMessaging.register] is what makes the instance addressable by
     * FCM — the FID exists without it, but nothing is registered to receive
     * messages, so pushes would be dropped. It is idempotent, and the scheduler
     * checks for existing [TokenRefreshWorker] instances, so invoking this
     * repeatedly will not reset the worker's period.
     */
    actual suspend fun currentInstallationId(): String? {
        return try {
            FirebaseMessaging.getInstance().register().await()
            val installationId = FirebaseInstallations.getInstance().id.await()
            if (registerInstallation(installationId)) installationId else null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            scheduler.scheduleRetry()
            null
        }
    }
}
