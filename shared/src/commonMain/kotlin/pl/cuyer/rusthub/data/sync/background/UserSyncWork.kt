package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Re-fetches the signed-in user after [pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase]
 * failed to. Deliberately not that use case: it queues this work on failure, so
 * calling it from here would queue itself again on every failed attempt.
 */
class UserSyncWork(
    private val repository: UserRepository,
    private val authDataSource: AuthDataSource,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult {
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
                    CrashReporter.recordException(result.exception)
                    workResult = BackgroundWorkResult.RETRY
                }
            }
        }
        return workResult
    }
}
