package pl.cuyer.rusthub.domain.model

import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
@Immutable
enum class AuthProvider {
    LOCAL,
    GOOGLE,
    VK,
    APPLE,
    ANONYMOUS
}

val AuthProvider.isPasswordBased: Boolean
    get() = this == AuthProvider.LOCAL

val AuthProvider.isAnonymous: Boolean
    get() = this == AuthProvider.ANONYMOUS

val AuthProvider.isSocial: Boolean
    get() = this == AuthProvider.GOOGLE ||
        this == AuthProvider.VK ||
        this == AuthProvider.APPLE
