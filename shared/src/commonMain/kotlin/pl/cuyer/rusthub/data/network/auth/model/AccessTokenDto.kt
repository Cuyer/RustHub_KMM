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
    val refreshToken: String? = null,
    /**
     * Non-null with a default rather than nullable: a missing key (old server) and an
     * unrecognised future constant both land on UNKNOWN via `coerceInputValues`,
     * which is what keeps this parseable in both directions.
     */
    val accountDurability: AccountDurabilityDto = AccountDurabilityDto.UNKNOWN,
    /** Raw ISO-8601; parsed defensively so a malformed value degrades to null. */
    val anonymousExpiresAt: String? = null,
    /** See TokenPairDto.created - same contract. */
    val created: Boolean? = null,
)

@Serializable
enum class AccountDurabilityDto {
    UNKNOWN,
    EXPIRING,
    PERMANENT,
}

