package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.AuthOutcome
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.registerInBackground

class AuthAnonymouslyUseCase(
    private val client: AuthRepository,
    private val dataSource: AuthDataSource,
    private val registrationManager: MessagingRegistrationManager,
    private val tokenRefresher: TokenRefresher,
) {
    operator fun invoke(): Flow<Result<AuthOutcome>> = channelFlow {
        client.authAnonymously().collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    with(result.data) {
                        // The server has the account now: a cancel from here on must not
                        // leave the phone with half a session.
                        withContext(NonCancellable) {
                            dataSource.insertUser(
                                email = null,
                                username = username,
                                accessToken = accessToken,
                                // Persist whatever the backend issued. Still null
                                // against a backend that predates guest refresh,
                                // which the Auth plugin handles by logging out -
                                // the old behaviour, not a regression.
                                refreshToken = refreshToken,
                                obfuscatedId = obfuscatedId,
                                provider = provider,
                                subscribed = subscribed,
                                emailConfirmed = true,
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
