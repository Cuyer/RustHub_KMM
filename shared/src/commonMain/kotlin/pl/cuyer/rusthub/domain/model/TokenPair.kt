package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
    val username: String,
    /** Null for accounts the backend holds no address for - see [pl.cuyer.rusthub.data.network.auth.model.TokenPairDto.email]. */
    val email: String?,
    val provider: AuthProvider,
    val subscribed: Boolean,
    val emailConfirmed: Boolean?,
    val obfuscatedId: String?,
    val accountDurability: AccountDurability = AccountDurability.Unknown,
    val anonymousExpiresAt: Instant? = null,
    /** Whether this request created the account; null when the backend did not say. */
    val created: Boolean? = null,
)
