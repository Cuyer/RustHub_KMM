package pl.cuyer.rusthub.data.network.auth.model

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.AuthProvider

@Serializable
data class UpgradeRequest(
    val username: String? = null,
    val password: String? = null,
    val email: String? = null,
    val token: String? = null,
    val provider: AuthProvider? = null,
    val code: String? = null,
    val deviceId: String? = null,
    val codeVerifier: String? = null,
    /** Sign in with Apple, first authorization only. */
    val displayName: String? = null,
)
