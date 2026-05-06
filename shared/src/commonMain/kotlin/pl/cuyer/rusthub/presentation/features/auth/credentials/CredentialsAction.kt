package pl.cuyer.rusthub.presentation.features.auth.credentials

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.VkAuthCode

@Immutable
sealed interface CredentialsAction {
    @Immutable
    data object OnSubmit : CredentialsAction
    @Immutable
    data class OnUsernameChange(val username: String) : CredentialsAction
    @Immutable
    data class OnPasswordChange(val password: String) : CredentialsAction
    @Immutable
    data object OnForgotPassword : CredentialsAction
    @Immutable
    data object OnNavigateUp : CredentialsAction
    @Immutable
    data class OnSocialLogin(val provider: AuthProvider) : CredentialsAction
    @Immutable
    data class OnVkAuthCode(val authCode: VkAuthCode) : CredentialsAction
    @Immutable
    data object OnVkLoginFailed : CredentialsAction
}
