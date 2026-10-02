package pl.cuyer.rusthub.data.local.auth

import android.content.Context
import android.os.Build
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CreateRestoreCredentialRequest
import androidx.credentials.CreateRestoreCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetRestoreCredentialOption
import androidx.credentials.RestoreCredential
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialPayload
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.util.ActivityProvider

/** No tokens/keys are persisted here, only ownership and retry/suppression markers. */
class AndroidRestoreCredentialStore(
    context: Context,
    private val manager: CredentialManager,
    private val activityProvider: ActivityProvider?,
    private val cacheMissingCredential: Boolean = true,
    private val now: () -> Long = System::currentTimeMillis,
) : RestoreCredentialStore {
    private val applicationContext = context.applicationContext
    private val mutex = Mutex()
    // Device-local markers: excluded by both backup allow-lists. Lazily opened on IO.
    private val preferences by lazy {
        applicationContext.getSharedPreferences("restore_credentials", Context.MODE_PRIVATE)
    }
    override val packageName: String = applicationContext.packageName
    override val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    override suspend fun shouldRestore(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            retryClearLocked()
            isSupported && !preferences.getBoolean(SUPPRESSED, false) &&
                !preferences.getBoolean(ATTEMPTED, false)
        }
    }

    override suspend fun isRegistered(accountId: String): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            retryClearLocked()
            val age = now() - preferences.getLong(REGISTERED_AT, 0)
            preferences.getString(REGISTERED, null) == accountId && age in 0 until RENEW_AFTER_MS
        }
    }

    override suspend fun create(
        accountId: String,
        requestJson: String,
    ): RestoreCredentialPayload? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!isSupported || activityProvider?.currentActivity() == null) return@withLock null
            retryClearLocked()
            val held = preferences.getString(HELD, null)
            // Creation also renews old keys. Clear only the local provider; the previous server
            // key stays valid during transfer, until its own expiry/pruning policy removes it.
            if (held != null) clearLocked()
            val generation = preferences.getLong(GENERATION, 0)
            // Remember even an unregistered key, so an interrupted upload is cleared on logout.
            check(preferences.edit().putString(HELD, accountId).commit())
            val response = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                try {
                    manager.createCredential(
                        activityProvider.credentialContext,
                        CreateRestoreCredentialRequest(requestJson, isCloudBackupEnabled = true),
                    )
                } catch (_: E2eeUnavailableException) {
                    manager.createCredential(
                        activityProvider.credentialContext,
                        CreateRestoreCredentialRequest(requestJson, isCloudBackupEnabled = false),
                    )
                }
            } ?: error("Restore credential provider timed out")
            val created = response as? CreateRestoreCredentialResponse
                ?: error("Unexpected restore registration response")
            RestoreCredentialPayload(created.responseJson, generation)
        }
    }

    override suspend fun retrieve(requestJson: String): RestoreCredentialPayload? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                retryClearLocked()
                if (!isSupported || preferences.getBoolean(SUPPRESSED, false)) return@withLock null
                val request = GetCredentialRequest(listOf(GetRestoreCredentialOption(requestJson)))
                val credential = try {
                    // Restore-only retrieval is silent and also runs without an Activity in
                    // the restricted backup process. Creation still requires an Activity.
                    val context = if (activityProvider?.currentActivity() == null) {
                        applicationContext
                    } else {
                        activityProvider.credentialContext
                    }
                    manager.getCredential(context, request).credential
                } catch (_: NoCredentialException) {
                    markAttemptedLocked()
                    return@withLock null
                } catch (_: GetCredentialUnsupportedException) {
                    markAttemptedLocked()
                    return@withLock null
                } catch (_: GetCredentialProviderConfigurationException) {
                    markAttemptedLocked()
                    return@withLock null
                }
                val restore = credential as? RestoreCredential
                    ?: error("Unexpected restore authentication response")
                RestoreCredentialPayload(
                    restore.authenticationResponseJson,
                    preferences.getLong(GENERATION, 0),
                )
            }
        }

    override suspend fun markRegistered(accountId: String, generation: Long): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (preferences.getLong(GENERATION, 0) != generation ||
                    preferences.getBoolean(CLEAR_PENDING, false)
                ) return@withLock false
                check(preferences.edit().putString(REGISTERED, accountId)
                    .putLong(REGISTERED_AT, now())
                    .putBoolean(SUPPRESSED, false).putBoolean(ATTEMPTED, true).commit())
                true
            }
        }

    override suspend fun acceptRestoredSession(accountId: String, generation: Long): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (preferences.getLong(GENERATION, 0) != generation ||
                    preferences.getBoolean(SUPPRESSED, false)
                ) return@withLock false
                // The destination creates its own key after login rather than reusing a sync mark.
                check(preferences.edit().putString(HELD, accountId).commit())
                true
            }
        }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        mutex.withLock { clearLocked() }
    }

    private suspend fun clearLocked() {
        // Durable intent comes first. A failed provider clear must never allow silent re-login.
        check(preferences.edit()
            .putLong(GENERATION, preferences.getLong(GENERATION, 0) + 1)
            .putBoolean(SUPPRESSED, true).putBoolean(CLEAR_PENDING, true)
            .remove(REGISTERED).remove(REGISTERED_AT).commit())
        retryClearLocked()
    }

    private suspend fun retryClearLocked() {
        if (!preferences.getBoolean(CLEAR_PENDING, false)) return
        if (isSupported) {
            val cleared = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                manager.clearCredentialState(
                    ClearCredentialStateRequest(
                        ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL,
                    ),
                )
                true
            }
            check(cleared == true) { "Restore credential clear will be retried" }
        }
        check(preferences.edit().remove(HELD).putBoolean(CLEAR_PENDING, false).commit())
    }

    private fun markAttemptedLocked() {
        // GMS may deliver the key after onRestoreFinished. Keep the launcher fallback eligible.
        if (!cacheMissingCredential) return
        check(preferences.edit().putBoolean(ATTEMPTED, true).commit())
    }

    private companion object {
        const val HELD = "held_account"
        const val REGISTERED = "registered_account"
        const val REGISTERED_AT = "registered_at"
        const val ATTEMPTED = "retrieval_attempted"
        const val SUPPRESSED = "restore_suppressed"
        const val CLEAR_PENDING = "clear_pending"
        const val GENERATION = "generation"
        const val PROVIDER_TIMEOUT_MS = 5_000L
        // Server keys live 180 days. Renew on a signed-in launch with a generous overlap.
        const val RENEW_AFTER_MS = 90L * 24 * 60 * 60 * 1_000
    }
}
