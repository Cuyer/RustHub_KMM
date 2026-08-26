package pl.cuyer.rusthub.presentation.features.auth.delete

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.AuthProvider

@Immutable
data class DeleteAccountState(
    val password: String = "",
    val passwordError: String? = null,
    val provider: AuthProvider? = null,
    val isLoading: Boolean = false,
    val hasSubscription: Boolean = false,
    /** True for auto-renewing plans only — lifetime has nothing to cancel in Play. */
    val hasAutoRenewingPlan: Boolean = false,
    val showSubscriptionDialog: Boolean = false
)
