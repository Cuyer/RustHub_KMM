package pl.cuyer.rusthub.data.network.auth.model

import kotlinx.serialization.Serializable

@Serializable
data class VkLoginRequest(
    val code: String,
    val deviceId: String,
    val codeVerifier: String,
)
