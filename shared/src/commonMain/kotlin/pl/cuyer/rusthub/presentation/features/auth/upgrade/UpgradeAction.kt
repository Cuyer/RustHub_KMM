package pl.cuyer.rusthub.presentation.features.auth.upgrade

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.VkAuthCode

@Immutable
sealed interface UpgradeAction {
    @Immutable
    data object OnSubmit : UpgradeAction
    @Immutable
    data class OnEmailChange(val email: String) : UpgradeAction
    @Immutable
    data class OnUsernameChange(val username: String) : UpgradeAction
    @Immutable
    data class OnPasswordChange(val password: String) : UpgradeAction
    @Immutable
    data object OnNavigateUp : UpgradeAction
    @Immutable
    data class OnSocialLogin(val provider: AuthProvider) : UpgradeAction
    @Immutable
    data class OnVkAuthCode(val authCode: VkAuthCode) : UpgradeAction
    @Immutable
    data object OnVkLoginFailed : UpgradeAction
}
