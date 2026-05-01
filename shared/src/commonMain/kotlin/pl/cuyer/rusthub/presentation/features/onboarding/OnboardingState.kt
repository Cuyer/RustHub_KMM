package pl.cuyer.rusthub.presentation.features.onboarding

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.AuthProvider

@Immutable
data class OnboardingState(
    val isLoading: Boolean = false,
    val loadingAuthProvider: AuthProvider? = null,
    val continueAsGuestLoading: Boolean = false,
    val email: String = "",
    val emailError: String? = null
)
