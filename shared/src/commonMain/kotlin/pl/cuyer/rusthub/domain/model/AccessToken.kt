package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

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
    val accountDurability: AccountDurability = AccountDurability.Unknown,
    val anonymousExpiresAt: Instant? = null,
    /** Whether this request created the account; null when the backend did not say. */
    val created: Boolean? = null,
)
