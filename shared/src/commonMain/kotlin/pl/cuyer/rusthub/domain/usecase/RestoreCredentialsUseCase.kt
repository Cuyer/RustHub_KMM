package pl.cuyer.rusthub.domain.usecase

import io.github.aakira.napier.Napier
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

class RestoreCredentialsUseCase(
    private val repository: RestoreCredentialsRepository,
    private val store: RestoreCredentialStore,
    private val authDataSource: AuthSessionDataSource,
) {
    private val mutex = Mutex()

    /** Called before the launcher constructs StartupViewModel and chooses its destination. */
    suspend fun restoreSession(): Boolean = mutex.withLock {
        if (!store.isSupported || authDataSource.getUserOnce() != null) return@withLock false
        try {
            if (!store.shouldRestore()) return@withLock false
            val challenge = repository.beginAuthentication(store.packageName)
            val proof = store.retrieve(challenge.requestJson) ?: return@withLock false
            val session = repository.finishAuthentication(challenge.challengeId, proof.responseJson)
            // A provider operation must never replace a session opened in the meantime.
            if (authDataSource.getUserOnce() != null) return@withLock false
            val accepted = store.acceptRestoredSession(
                session.obfuscatedId?.takeIf(String::isNotBlank) ?: session.username,
                proof.generation,
            )
            if (!accepted) return@withLock false
            authDataSource.insertUser(
                email = session.email,
                username = session.username,
                accessToken = session.accessToken,
                refreshToken = session.refreshToken,
                obfuscatedId = session.obfuscatedId,
                provider = session.provider,
                subscribed = session.subscribed,
                emailConfirmed = session.emailConfirmed ?: false,
                accountDurability = session.accountDurability,
                anonymousExpiresAt = session.anonymousExpiresAt,
            )
            true
        } catch (error: Exception) {
            error.rethrowIfCancellation()
            // Silent, optional auth. Do not put provider availability/network errors in the UI.
            Napier.w(tag = TAG, message = "Restore sign-in unavailable: ${error::class.simpleName}")
            false
        }
    }

    /** Covers returning users, every login/registration, guest upgrades and account switches. */
    suspend fun ensureKey(): Unit = mutex.withLock {
        if (!store.isSupported) return@withLock
        try {
            val user = authDataSource.getUserOnce() ?: return@withLock
            val accountId = user.restoreAccountId()
            if (store.isRegistered(accountId)) return@withLock
            val challenge = repository.beginRegistration(store.packageName)
            // Beginning registration may have refreshed/revoked the current bearer session.
            if (authDataSource.getUserOnce()?.restoreAccountId() != accountId) return@withLock
            val created = store.create(accountId, challenge.requestJson) ?: return@withLock
            repository.finishRegistration(challenge.challengeId, created.responseJson)
            if (authDataSource.getUserOnce()?.restoreAccountId() == accountId) {
                store.markRegistered(accountId, created.generation)
            }
        } catch (error: Exception) {
            error.rethrowIfCancellation()
            Napier.w(tag = TAG, message = "Restore key unavailable: ${error::class.simpleName}")
        }
    }

    private fun User.restoreAccountId(): String =
        obfuscatedId?.takeIf(String::isNotBlank) ?: username

    private companion object { const val TAG = "restore_credentials" }
}
