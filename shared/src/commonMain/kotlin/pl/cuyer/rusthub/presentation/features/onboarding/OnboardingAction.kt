package pl.cuyer.rusthub.presentation.features.onboarding

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.VkAuthCode

@Immutable
sealed interface OnboardingAction {
    @Immutable
    data object OnContinueAsGuest : OnboardingAction
    @Immutable
    data class OnEmailChange(val email: String) : OnboardingAction
    @Immutable
    data object OnContinueWithEmail : OnboardingAction
    @Immutable
    data class OnSocialLogin(val provider: AuthProvider) : OnboardingAction
    @Immutable
    data class OnVkAuthCode(val authCode: VkAuthCode) : OnboardingAction
    @Immutable
    data object OnVkLoginFailed : OnboardingAction
    @Immutable
    data object OnPrivacyPolicy : OnboardingAction
    @Immutable
    data object OnTerms : OnboardingAction
}
