package pl.cuyer.rusthub.presentation.features.onboarding

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.AuthProvider

@Immutable
data class OnboardingState(
    val isLoading: Boolean = false,
    val loadingAuthProvider: AuthProvider? = null,
    val isSocialAuthConfigResolved: Boolean = false,
    val availableSocialAuthProviders: ImmutableList<AuthProvider> = persistentListOf(),
    val continueAsGuestLoading: Boolean = false,
    /** A sign-in call has waited long enough to say it is verifying the device. */
    val isVerifyingDevice: Boolean = false,
    val email: String = "",
    val emailError: String? = null
)
