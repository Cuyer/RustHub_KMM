package pl.cuyer.rusthub.data.network.auth.model

import kotlinx.serialization.Serializable

@Serializable
data class AccessTokenDto(
    val accessToken: String,
    val username: String,
    val provider: String,
    val subscribed: Boolean = false,
    val obfuscatedId: String? = null,
    /**
     * Anonymous sessions carry a refresh token now. Nullable with a default so
     * this build still parses a response from a backend that predates it.
     */
    val refreshToken: String? = null
)
