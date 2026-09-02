package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SocialCredential

/**
 * Signs a guest in to the account a social identity already belongs to,
 * abandoning the guest. Routes to the provider's login; the guest's local
 * cache is cleared by that login itself, on success, before the new session
 * is persisted — see [clearGuestDataBeforeSwitch].
 */
class SignInToExistingAccountUseCase(
    private val loginWithGoogle: LoginWithGoogleUseCase,
    private val loginWithApple: LoginWithAppleUseCase,
    private val loginWithVk: LoginWithVkUseCase,
) {
    operator fun invoke(credential: SocialCredential): Flow<Result<Unit>> =
        when (credential) {
            is SocialCredential.Google -> loginWithGoogle(credential.idToken)
            is SocialCredential.Apple ->
                loginWithApple(credential.identityToken, credential.displayName)
            is SocialCredential.Vk -> loginWithVk(credential.authCode)
        }
}
