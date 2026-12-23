package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.model.VkAuthCode
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.registerInBackground

class LoginWithVkUseCase(
    private val client: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(authCode: VkAuthCode): Flow<Result<AuthOutcome>> = channelFlow {
        client.loginWithVk(
            code = authCode.code,
            deviceId = authCode.deviceId,
            codeVerifier = authCode.codeVerifier,
        ).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
                        // The server has the account now: a cancel from here on must not
                        // leave the phone with half a session.
                        withContext(NonCancellable) {
                            dataSource.clearGuestDataBeforeSwitch()
                            dataSource.insertUser(
                                email = email,
                                username = username,
                                accessToken = accessToken,
                                refreshToken = refreshToken,
                                obfuscatedId = obfuscatedId,
                                provider = provider,
                                subscribed = subscribed,
                                emailConfirmed = emailConfirmed ?: true,
                                accountDurability = accountDurability,
                                anonymousExpiresAt = anonymousExpiresAt
                            )
                            tokenRefresher.clear()
                            registrationManager.registerInBackground()
                        }
                        send(Result.Success(AuthOutcome(created = created)))
                    }
                }
                is Result.Error -> send(Result.Error(result.exception))
            }
        }
    }
}
