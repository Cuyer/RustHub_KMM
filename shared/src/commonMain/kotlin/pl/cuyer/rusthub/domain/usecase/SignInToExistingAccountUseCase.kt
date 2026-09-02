package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SocialCredential
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource

/**
 * Signs a guest in to the account a social identity already belongs to,
 * abandoning the guest.
 *
 * The guest's follows and subscriptions stay on the server under the guest
 * account, which the reaper eventually collects; what must not happen is the
 * guest's local cache surfacing under the account being signed in to. It is
 * cleared before the sign-in rather than after: if the sign-in fails, the
 * guest session is untouched and the next sync rebuilds its cache from the
 * server, whereas clearing afterwards would open a window in which the new
 * account's sync could push the guest's queued operations.
 */
class SignInToExistingAccountUseCase(
    private val authDataSource: AuthDataSource,
    private val loginWithGoogle: LoginWithGoogleUseCase,
    private val loginWithApple: LoginWithAppleUseCase,
    private val loginWithVk: LoginWithVkUseCase,
) {
    operator fun invoke(credential: SocialCredential): Flow<Result<Unit>> = flow {
        authDataSource.clearLocalUserData()
        emitAll(
            when (credential) {
                is SocialCredential.Google -> loginWithGoogle(credential.idToken)
                is SocialCredential.Apple ->
                    loginWithApple(credential.identityToken, credential.displayName)
                is SocialCredential.Vk -> loginWithVk(credential.authCode)
            }
        )
    }
}
