package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class AccessToken(
    val accessToken: String,
    val username: String,
    val provider: AuthProvider,
    val subscribed: Boolean,
    val obfuscatedId: String?,
    /**
     * Present for anonymous sessions issued by a backend that supports guest
     * refresh. Null against an older backend, which leaves the session in the
     * pre-existing "expires and cannot be renewed" state rather than breaking.
     */
    val refreshToken: String?,
)
