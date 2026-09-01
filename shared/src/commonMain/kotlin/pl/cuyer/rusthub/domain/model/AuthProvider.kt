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

/**
 * Whether deleting this account has to ask for a password.
 *
 * Only [AuthProvider.LOCAL] accounts have one. Social accounts authenticate through
 * their provider, and an anonymous account has an empty password hash it was never
 * given - so gating on [isSocial] alone left guests staring at a required field they
 * could not possibly fill, which mattered the moment guests were offered Delete.
 * Mirrors the server, which requires a password only for LOCAL.
 */
val AuthProvider.requiresPasswordToDelete: Boolean
    get() = this == AuthProvider.LOCAL
