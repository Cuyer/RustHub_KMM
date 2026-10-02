package pl.cuyer.rusthub.data.local.auth

import database.UserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.time.Instant
import pl.cuyer.rusthub.common.Constants
import pl.cuyer.rusthub.data.local.mapper.toUser
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.exception.SessionPersistenceException
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource

/** The same Room rows and Keystore token store for foreground and backup-process sign-in. */
class PersistedAuthSessionDataSource(
    db: RustHubDatabase,
    private val secureTokenStorage: SecureTokenStorage,
) : AuthSessionDataSource {
    private val authDao = db.authDao()

    override suspend fun insertUser(
        email: String?,
        username: String,
        accessToken: String,
        refreshToken: String?,
        obfuscatedId: String?,
        provider: AuthProvider,
        subscribed: Boolean,
        emailConfirmed: Boolean,
        accountDurability: AccountDurability,
        anonymousExpiresAt: Instant?,
    ) = withContext(Dispatchers.IO) {
        val tokens = SecureTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            obfuscatedId = obfuscatedId,
        )
        try {
            secureTokenStorage.save(tokens)
            authDao.upsertUser(
                UserEntity(
                    id = Constants.DEFAULT_KEY,
                    email = email,
                    username = username,
                    provider = provider.name,
                    subscribed = if (subscribed) 1L else 0L,
                    email_confirmed = if (emailConfirmed) 1L else 0L,
                    // Null preserves Unknown across a restart; 0/1 are the two
                    // states the server has actually reported.
                    anon_durable = when (accountDurability) {
                        AccountDurability.Unknown -> null
                        AccountDurability.Expiring -> 0L
                        AccountDurability.Permanent -> 1L
                    },
                    anon_expires_at = anonymousExpiresAt?.toString(),
                )
            )
            authDao.clearLegacyTokens()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            runCatching { secureTokenStorage.clear() }
            runCatching { authDao.deleteUser() }
            throw SessionPersistenceException("Failed to persist authenticated session", e)
        }
    }

    override suspend fun getUserOnce() = withContext(Dispatchers.IO) {
        val entity = authDao.getUser() ?: return@withContext null
        val tokens = secureTokenStorage.load() ?: return@withContext null
        entity.toUser(tokens)
    }
}
