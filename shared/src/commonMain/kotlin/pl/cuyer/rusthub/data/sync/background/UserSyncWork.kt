package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Re-fetches the signed-in user after [pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase]
 * failed to. Deliberately not that use case: it queues this work on failure, so
 * calling it from here would queue itself again on every failed attempt.
 *
 * Owed only while there is an account to sync. The host keeps a one-time run
 * until it succeeds, so a sign-out after the enqueue has to end it here rather
 * than leave it calling `/me` with no bearer on every backoff. Production
 * sessions on 2026-09-25 show exactly that after an account deletion: a 401
 * thirty seconds later, another a minute after that, and the process woken at
 * two in the morning for one more, with a non-fatal filed each time.
 */
class UserSyncWork(
    private val repository: UserRepository,
    private val authDataSource: AuthDataSource,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult {
        if (authDataSource.getUserOnce() == null) return BackgroundWorkResult.SUCCESS
        var workResult = BackgroundWorkResult.SUCCESS
        repository.getUser().collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    val current = authDataSource.getUserOnce()
                    if (current != null) {
                        val user = result.data
                        authDataSource.insertUser(
                            email = user.email,
                            username = user.username,
                            accessToken = current.accessToken,
                            refreshToken = current.refreshToken,
                            obfuscatedId = user.obfuscatedId ?: current.obfuscatedId,
                            provider = user.provider,
                            subscribed = user.subscribed,
                            emailConfirmed = user.emailConfirmed,
                            accountDurability = user.accountDurability,
                            anonymousExpiresAt = user.anonymousExpiresAt
                        )
                    }
                    workResult = BackgroundWorkResult.SUCCESS
                }
                is Result.Error -> {
                    // The row went away while the request was out - a sign-out,
                    // or the 401 path revoking the session - so whatever the
                    // server answered, there is nothing left to retry for.
                    if (authDataSource.getUserOnce() == null) {
                        workResult = BackgroundWorkResult.SUCCESS
                        return@collectLatest
                    }
                    // A transport failure was recorded where it happened, with
                    // the engine's own stack (safeApiCall); recording the
                    // ConnectivityException it was mapped to filed the same
                    // offline moment twice.
                    if (result.exception !is ConnectivityException) {
                        CrashReporter.recordException(result.exception)
                    }
                    workResult = BackgroundWorkResult.RETRY
                }
            }
        }
        return workResult
    }
}
