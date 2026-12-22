package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.registerInBackground

class UpgradeAccountUseCase(
    private val repository: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(username: String, email: String, password: String): Flow<Result<Unit>> = channelFlow {
        // Anonymous → credentialed account upgrade is conceptually a register
        // step. Same trim policy as RegisterUserUseCase: drop boundary
        // whitespace from email + username, preserve password as typed.
        val trimmedUsername = username.trim()
        val trimmedEmail = email.trim()
        repository.upgrade(trimmedUsername, trimmedEmail, password).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
                        dataSource.insertUser(
                            // Persist the same values we sent. Spelled out
                            // because inside `with(result.data)` a bare
                            // `email` is the untrimmed parameter above, not
                            // TokenPair's echo.
                            email = trimmedEmail,
                            username = trimmedUsername,
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            obfuscatedId = obfuscatedId,
                            provider = provider,
                            subscribed = subscribed,
                            emailConfirmed = emailConfirmed ?: false,
                            accountDurability = accountDurability,
                            anonymousExpiresAt = anonymousExpiresAt
                        )
                        tokenRefresher.clear()
                        registrationManager.registerInBackground()
                        send(Result.Success(Unit))
                    }
                }

                is Result.Error -> send(Result.Error(result.exception))
            }
        }
    }
}
