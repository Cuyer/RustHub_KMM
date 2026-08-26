package pl.cuyer.rusthub.data.network.auth.model

import kotlinx.serialization.Serializable

/**
 * @param displayName Apple returns the user's name only on their first
 * authorization, so this is sent once and omitted on later sign-ins.
 */
@Serializable
data class AppleLoginRequest(
    val token: String,
    val displayName: String? = null,
)
