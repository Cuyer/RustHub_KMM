package pl.cuyer.rusthub.presentation.features.auth.credentials

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.AuthProvider
import androidx.compose.runtime.Immutable

@Immutable
data class CredentialsState(
    val email: String,
    val userExists: Boolean,
    val provider: AuthProvider? = null,
    val isSocialAuthConfigResolved: Boolean = false,
    val availableSocialAuthProviders: ImmutableList<AuthProvider> = persistentListOf(),
    val username: String = "",
    val password: String = "",
    val usernameError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val loadingAuthProvider: AuthProvider? = null,
    /** A sign-in call has waited long enough to say it is verifying the device. */
    val isVerifyingDevice: Boolean = false,
)
