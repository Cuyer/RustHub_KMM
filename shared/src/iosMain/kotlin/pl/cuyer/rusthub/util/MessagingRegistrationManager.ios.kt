package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository

/**
 * iOS twin of the Android manager: fetches the Firebase installation id
 * through [IosMessagingBridge] (the host links FirebaseInstallations) and
 * registers it with the backend. Same race-collapsing mutex + in-memory
 * cache: a fresh process re-registers once, repairing anything the backend
 * lost, and the scheduler retries transient failures.
 */
actual class MessagingRegistrationManager actual constructor(
    private val repository: MessagingRegistrationRepository,
    private val scheduler: MessagingTokenScheduler
) {
    private val registrationMutex = Mutex()
    private var lastRegisteredId: String? = null

    actual suspend fun registerInstallation(installationId: String): Boolean {
        if (installationId.isBlank()) return false
        return registrationMutex.withLock {
            if (installationId == lastRegisteredId) return@withLock true
            try {
                registerFetchedInstallationId(installationId, repository, scheduler)
                    .also { registered -> if (registered) lastRegisteredId = installationId }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                CrashReporter.recordException(e)
                scheduler.scheduleRetry()
                false
            }
        }
    }

    actual suspend fun currentInstallationId(): String? {
        val fetch = IosMessagingBridge.fetchInstallationId ?: return null
        val installationId = suspendCancellableCoroutine<String?> { cont ->
            fetch { id, error ->
                if (error != null) Napier.w { "Installation id fetch failed: $error" }
                if (cont.isActive) cont.resume(id)
            }
        } ?: return null
        return if (registerInstallation(installationId)) installationId else null
    }
}
