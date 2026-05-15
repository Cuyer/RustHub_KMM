package pl.cuyer.rusthub.presentation.features.auth.confirm

import pl.cuyer.rusthub.domain.model.AuthProvider
import androidx.compose.runtime.Immutable

@Immutable
data class ConfirmEmailState(
    val email: String = "",
    val provider: AuthProvider? = null,
    val isLoading: Boolean = false,
    val resendLoading: Boolean = false,
    /**
     * Seconds remaining before the resend button can be pressed again.
     * Zero means resend is available. Lives on the ViewModel so it survives
     * configuration changes (Android viewModelScope-backed).
     */
    val resendCooldownSeconds: Int = 0,
) {
    /** True when the user can tap the resend button. */
    val canResend: Boolean get() = !resendLoading && resendCooldownSeconds == 0
}
