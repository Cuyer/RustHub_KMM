package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
data class User(
    val email: String?,
    val username: String,
    val accessToken: String,
    val refreshToken: String?,
    val obfuscatedId: String?,
    val provider: AuthProvider,
    val subscribed: Boolean,
    val emailConfirmed: Boolean,
    /** Meaningful only for [AuthProvider.ANONYMOUS]; [AccountDurability.Unknown] elsewhere. */
    val accountDurability: AccountDurability = AccountDurability.Unknown,
    /** Non-null exactly when [accountDurability] is [AccountDurability.Expiring]. */
    val anonymousExpiresAt: Instant? = null,
)
