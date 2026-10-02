package pl.cuyer.rusthub.util

import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

actual class MessagingRegistrationManager actual constructor(
    private val repository: MessagingRegistrationRepository,
    private val scheduler: MessagingTokenScheduler,
    private val auth: AuthDataSource,
) {
    /**
     * Several paths race to register on a cold start — anonymous auth, the
     * startup check, and FCM's own `onRegistered` callback all fire within a
     * few hundred milliseconds of each other. The mutex collapses them into a
     * single request and the cache keeps the later ones from repeating it.
     *
     * Deliberately in-memory: a fresh process registers once again, so a record
     * the backend lost is repaired on the next launch rather than never.
     */
    private val registrationMutex = Mutex()
    private var lastRegistration: Pair<String, String>? = null

    actual suspend fun registerInstallation(installationId: String): Boolean {
        if (installationId.isBlank()) return false
        return registrationMutex.withLock {
            val user = auth.getUserOnce() ?: return@withLock false
            val identity = (user.obfuscatedId ?: user.username) to installationId
            if (identity == lastRegistration) return@withLock true
            try {
                registerFetchedInstallationId(installationId, repository, scheduler)
                    .also { registered -> if (registered) lastRegistration = identity }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                CrashReporter.recordException(e)
                scheduler.scheduleRetry()
                false
            }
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
