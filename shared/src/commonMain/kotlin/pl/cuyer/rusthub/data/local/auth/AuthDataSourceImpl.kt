package pl.cuyer.rusthub.data.local.auth

import database.UserEntity
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.Constants
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.data.local.mapper.toUser
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.exception.SessionPersistenceException
import pl.cuyer.rusthub.domain.model.AuthProvider
import kotlin.time.Instant
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.filters.FiltersDataSource
import pl.cuyer.rusthub.domain.repository.filtersOptions.FiltersOptionsDataSource
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.search.ItemSearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.search.MonumentSearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.search.SearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.steam.SteamUserDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AuthLogoutLogger
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.UserSyncScheduler
import pl.cuyer.rusthub.util.rethrowIfCancellation

class AuthDataSourceImpl(
    db: RustHubDatabase,
    val tokenRefresher: TokenRefresher,
    private val secureTokenStorage: SecureTokenStorage,
    private val serverDataSource: ServerDataSource,
    private val filtersDataSource: FiltersDataSource,
    private val filtersOptionsDataSource: FiltersOptionsDataSource,
    private val searchQueryDataSource: SearchQueryDataSource,
    private val itemSearchQueryDataSource: ItemSearchQueryDataSource,
    private val monumentSearchQueryDataSource: MonumentSearchQueryDataSource,
    private val favouriteSyncDataSource: FavouriteSyncDataSource,
    private val subscriptionSyncDataSource: SubscriptionSyncDataSource,
    private val raidDataSource: RaidDataSource,
    private val steamUserDataSource: SteamUserDataSource,
    private val steamPresenceDataSource: SteamPresenceDataSource,
    private val alarmScheduler: AlarmScheduler,
    private val userSyncScheduler: UserSyncScheduler,
) : AuthDataSource, Queries(db) {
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
    ) {
        withContext(Dispatchers.IO) {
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
                Napier.e(e) { "Failed to persist authenticated session" }
                CrashReporter.recordException(e)
                runCatching { secureTokenStorage.clear() }
                    .onFailure { clearError ->
                        clearError.rethrowIfCancellation()
                        CrashReporter.recordException(clearError)
                    }
                throw SessionPersistenceException("Failed to persist authenticated session", e)
            }
            filtersDataSource.ensureDefaultFilters()
            CrashReporter.setUserId(username)
        }
    }

    override suspend fun deleteUser() {
        withContext(Dispatchers.IO) {
            AuthLogoutLogger.debug(
                event = "local.deleteUser.start",
                details = AuthLogoutLogger.userSnapshot(getUserOnce())
            )
            deleteStep("delete_user_row") { authDao.deleteUser() }
            deleteStep("clear_legacy_tokens") { authDao.clearLegacyTokens() }
            deleteStep("clear_secure_tokens") { secureTokenStorage.clear() }
            clearUserScopedData(logPrefix = "local.deleteUser")
            // A user refresh queued by a failed /me before the sign-out would
            // otherwise keep running against no account; see UserSyncWork.
            deleteStep("cancel_user_sync") { userSyncScheduler.cancel() }
            deleteStep("clear_token_refresher") { tokenRefresher.clear() }
            CrashReporter.setUserId(null)
            AuthLogoutLogger.debug(
                event = "local.deleteUser.done",
                details = AuthLogoutLogger.userSnapshot(getUserOnce())
            )
        }
    }

    override suspend fun clearLocalUserData() {
        withContext(Dispatchers.IO) {
            AuthLogoutLogger.debug(
                event = "local.clearUserData.start",
                details = AuthLogoutLogger.userSnapshot(getUserOnce())
            )
            clearUserScopedData(logPrefix = "local.clearUserData")
            AuthLogoutLogger.debug("local.clearUserData.done")
        }
    }

    /** The account-scoped caches, shared by a full logout and an account switch. */
    private suspend fun clearUserScopedData(logPrefix: String) {
        deleteStep("delete_servers", logPrefix) { serverDataSource.deleteServers() }
        deleteStep("clear_filters", logPrefix) { filtersDataSource.clearFilters() }
        deleteStep("clear_filter_options", logPrefix) { filtersOptionsDataSource.clearFiltersOptions() }
        deleteStep("clear_search_queries", logPrefix) { searchQueryDataSource.clearQueries() }
        deleteStep("clear_item_search_queries", logPrefix) { itemSearchQueryDataSource.clearQueries() }
        deleteStep("clear_monument_search_queries", logPrefix) { monumentSearchQueryDataSource.clearQueries() }
        deleteStep("clear_favourite_sync", logPrefix) { favouriteSyncDataSource.clearOperations() }
        deleteStep("clear_subscription_sync", logPrefix) { subscriptionSyncDataSource.clearOperations() }
        // Alarms must be cancelled from the still-populated table: once the rows are gone
        // there is nothing left to derive the pending alarm ids from, and a scheduled raid
        // reminder would fire for whoever signs in next.
        deleteStep("cancel_raid_alarms", logPrefix) {
            raidDataSource.observeRaids().first().forEach(alarmScheduler::cancel)
        }
        deleteStep("clear_raids", logPrefix) { raidDataSource.clear() }
        // Third-party personal data: personas and hour-by-hour online history of the players
        // this account was tracking. Wiped with everything else rather than inherited.
        deleteStep("clear_steam_users", logPrefix) { steamUserDataSource.clear() }
        deleteStep("clear_steam_presence", logPrefix) { steamPresenceDataSource.clear() }
    }

    override fun getUser(): Flow<User?> {
        return authDao.observeUser()
            .map { entity ->
                if (entity == null) return@map null
                val tokens = loadTokensWithLegacyFallback()
                if (tokens == null) {
                    // Wiersz w userEntity jest, ale tokenów brak — niespójny
                    // stan (np. po reinstalacji aplikacji albo skasowaniu
                    // wpisu w Keychain). Czyścimy resztę i zwracamy null —
                    // UI potraktuje to jak brak zalogowanego użytkownika.
                    safeExecuteAsync { authDao.deleteUser() }
                    return@map null
                }
                entity.toUser(tokens)
            }
            .flowOn(Dispatchers.Default)
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    override suspend fun getUserOnce(): User? {
        return withContext(Dispatchers.IO) {
            val entity = safeQueryAsync(null) { authDao.getUser() } ?: return@withContext null
            val tokens = try {
                loadTokensWithLegacyFallback()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                CrashReporter.recordException(e)
                throw e
            } ?: run {
                safeExecuteAsync { authDao.deleteUser() }
                return@withContext null
            }
            entity.toUser(tokens)
        }
    }

    override suspend fun updateEmailConfirmed(confirmed: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                authDao.updateEmailConfirmed(
                    id = Constants.DEFAULT_KEY,
                    confirmed = if (confirmed) 1L else 0L,
                )
            }
        }
    }

    override suspend fun updateSubscribed(subscribed: Boolean) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                authDao.updateSubscribed(
                    id = Constants.DEFAULT_KEY,
                    subscribed = if (subscribed) 1L else 0L,
                )
            }
        }
    }

    private suspend fun loadTokensWithLegacyFallback(): SecureTokens? {
        secureTokenStorage.load()?.let {
            safeExecuteAsync { authDao.clearLegacyTokens() }
            return it
        }

        val legacy = safeQueryAsync(null) { authDao.selectLegacyTokens() }
            ?: return null
        val accessToken = legacy.access_token
        if (accessToken.isNullOrBlank()) {
            safeExecuteAsync { authDao.clearLegacyTokens() }
            return null
        }

        val tokens = SecureTokens(
            accessToken = accessToken,
            refreshToken = legacy.refresh_token,
            obfuscatedId = legacy.obfuscated_id,
        )
        secureTokenStorage.save(tokens)
        safeExecuteAsync { authDao.clearLegacyTokens() }
        return tokens
    }

    private suspend fun deleteStep(
        name: String,
        logPrefix: String = "local.deleteUser",
        block: suspend () -> Unit,
    ) {
        AuthLogoutLogger.debug("$logPrefix.$name.start")
        try {
            block()
            AuthLogoutLogger.debug("$logPrefix.$name.done")
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            AuthLogoutLogger.warn(
                event = "$logPrefix.$name.failed",
                details = AuthLogoutLogger.throwableSummary(e),
                throwable = e
            )
            CrashReporter.recordException(e)
        }
    }
}
