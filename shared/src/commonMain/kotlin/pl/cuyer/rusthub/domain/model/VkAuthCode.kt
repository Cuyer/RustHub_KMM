package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class VkAuthCode(
    val code: String,
    val deviceId: String,
    val codeVerifier: String,
)
