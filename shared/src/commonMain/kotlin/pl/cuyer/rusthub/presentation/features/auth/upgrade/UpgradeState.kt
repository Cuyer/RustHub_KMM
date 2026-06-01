package pl.cuyer.rusthub.presentation.features.auth.upgrade

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.AuthProvider

@Immutable
data class UpgradeState(
    val isSocialAuthConfigResolved: Boolean = false,
    val availableSocialAuthProviders: ImmutableList<AuthProvider> = persistentListOf(),
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val usernameError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val loadingAuthProvider: AuthProvider? = null,
)
