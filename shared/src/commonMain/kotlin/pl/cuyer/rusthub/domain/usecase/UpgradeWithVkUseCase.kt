package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.VkAuthCode
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.registerInBackground

class UpgradeWithVkUseCase(
    private val repository: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(authCode: VkAuthCode): Flow<Result<Unit>> = channelFlow {
        repository.upgradeWithVk(
            code = authCode.code,
            deviceId = authCode.deviceId,
            codeVerifier = authCode.codeVerifier,
        ).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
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
                        send(Result.Success(Unit))
                    }
                }
                is Result.Error -> send(Result.Error(result.exception))
            }
        }
    }
}
