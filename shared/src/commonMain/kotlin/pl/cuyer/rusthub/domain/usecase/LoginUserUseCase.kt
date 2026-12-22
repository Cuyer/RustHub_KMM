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

class LoginUserUseCase(
    private val client: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(
        username: String,
        password: String,
    ): Flow<Result<AuthOutcome>> = channelFlow {
        client.login(username = username, password = password).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
                        dataSource.clearGuestDataBeforeSwitch()
                        dataSource.insertUser(
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            username = this.username,
                            email = email,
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
