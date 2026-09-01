package pl.cuyer.rusthub.data.network.user.model

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.data.network.auth.model.AccountDurabilityDto

@Serializable
data class UserInfoDto(
    val username: String,
    val email: String? = null,
    val provider: String,
    val emailConfirmed: Boolean,
    val subscribed: Boolean,
    val obfuscatedId: String? = null,
    val favourites: List<String> = emptyList(),
    val subscriptions: List<String> = emptyList(),
    /** See AccessTokenDto.accountDurability - same contract. */
    val accountDurability: AccountDurabilityDto = AccountDurabilityDto.UNKNOWN,
    val anonymousExpiresAt: String? = null,
)
