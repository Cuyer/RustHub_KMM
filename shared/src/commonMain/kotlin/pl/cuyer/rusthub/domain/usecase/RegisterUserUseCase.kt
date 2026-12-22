package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.registerInBackground

class RegisterUserUseCase(
    private val client: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(
        email: String,
        password: String,
        username: String
    ): Flow<Result<AuthOutcome>> = channelFlow {
        // Trim leading/trailing whitespace defensively at the boundary so the
        // backend never sees " user@example.com " just because a paste / soft
        // keyboard slipped in an extra space. The ViewModel also trims at
        // submit time; this is belt-and-braces for any future callers.
        // Password is intentionally NOT trimmed — whitespace can be a valid
        // (if unusual) part of a password.
        val trimmedEmail = email.trim()
        val trimmedUsername = username.trim()
        client.register(
            email = trimmedEmail,
            password = password,
            username = trimmedUsername
        ).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
                        dataSource.clearGuestDataBeforeSwitch()
                        dataSource.insertUser(
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            // Persist the same values we sent. Spelled out
                            // because inside `with(result.data)` a bare
                            // `email` is the untrimmed parameter above, not
                            // TokenPair's echo.
                            username = trimmedUsername,
                            email = trimmedEmail,
                            obfuscatedId = obfuscatedId,
                            provider = provider,
                            subscribed = subscribed,
                            emailConfirmed = emailConfirmed ?: false,
                            accountDurability = accountDurability,
                            anonymousExpiresAt = anonymousExpiresAt
                        )
                        tokenRefresher.clear()
                        registrationManager.registerInBackground()
                        send(Result.Success(AuthOutcome(created = created)))
                    }
                }

                is Result.Error -> {
                    send(Result.Error(result.exception))
                }

            }
        }
    }
}
