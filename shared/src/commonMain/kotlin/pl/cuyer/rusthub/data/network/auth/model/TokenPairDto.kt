package pl.cuyer.rusthub.data.network.auth.model

import kotlinx.serialization.Serializable

@Serializable
data class TokenPairDto(
    val accessToken: String,
    val refreshToken: String,
    val username: String,
    /**
     * Nullable because the backend genuinely sends `"email": null`: anonymous
     * accounts have none, and neither do external-provider sign-ins that
     * withhold it (VK, and Apple after the first authorization).
     *
     * It must also carry a default. `coerceInputValues` only substitutes the
     * declared default when it meets a `null` for a non-nullable property -
     * with no default it cannot rescue anything and throws instead, failing
     * the whole refresh and logging the user out.
     */
    val email: String? = null,
    val provider: String,
    val subscribed: Boolean = false,
    val emailConfirmed: Boolean? = null,
    val obfuscatedId: String? = null,
    /** See AccessTokenDto.accountDurability - same contract. */
    val accountDurability: AccountDurabilityDto = AccountDurabilityDto.UNKNOWN,
    val anonymousExpiresAt: String? = null,
    /**
     * Whether this very request created the account: true for a sign-up, false
     * for a returning sign-in. Null when the backend does not send it, which is
     * what one predating the flag does; defaulted so a missing key still parses.
     */
    val created: Boolean? = null,
)
