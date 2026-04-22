
package pl.cuyer.rusthub.presentation.navigation

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

@Serializable
@SerialName("Onboarding")
@Immutable
data object Onboarding : AppDestination

@Serializable
@SerialName("Credentials")
@Immutable
data class Credentials(
    val email: String,
    val exists: Boolean,
    val provider: AuthProvider? = null
) : AppDestination

@Serializable
@SerialName("ServerList")
@Immutable
data object ServerList : AppDestination

@Serializable
@SerialName("Settings")
@Immutable
data object Settings : AppDestination

@Serializable
@SerialName("ChangePassword")
@Immutable
data object ChangePassword : AppDestination

@Serializable
@SerialName("DeleteAccount")
@Immutable
data object DeleteAccount : AppDestination

@Serializable
@SerialName("UpgradeAccount")
@Immutable
data class UpgradeAccount(val source: AppDestination? = null) : AppDestination

@Serializable
@SerialName("ConfirmEmail")
@Immutable
data class ConfirmEmail(val source: AppDestination? = null) : AppDestination

@Serializable
@SerialName("ServerDetails")
@Immutable
data class ServerDetails(
    val id: Long,
    val name: String
) : AppDestination

@Serializable
@SerialName("ItemList")
@Immutable
data object ItemList : AppDestination

@Serializable
@SerialName("ItemDetails")
@Immutable
data class ItemDetails(
    val id: Long,
    val name: String? = null,
) : AppDestination

@Serializable
@SerialName("MonumentList")
@Immutable
data object MonumentList : AppDestination

@Serializable
@SerialName("MonumentDetails")
@Immutable
data class MonumentDetails(
    val slug: String,
) : AppDestination

@Serializable
@SerialName("RaidScheduler")
@Immutable
data object RaidScheduler : AppDestination

@Serializable
@SerialName("RaidForm")
@Immutable
data class RaidForm(val raid: Raid? = null) : AppDestination

@Serializable
@SerialName("RaidDetail")
@Immutable
data class RaidDetail(val raid: Raid) : AppDestination

@Serializable
@SerialName("PrivacyPolicy")
@Immutable
data object PrivacyPolicy : AppDestination

@Serializable
@SerialName("ResetPassword")
@Immutable
data class ResetPassword(val email: String) : AppDestination

@Serializable
@SerialName("Terms")
@Immutable
data object Terms : AppDestination

@Serializable
@SerialName("About")
@Immutable
data object About : AppDestination

@Serializable
@SerialName("Subscription")
@Immutable
data class Subscription(
    val plan: SubscriptionPlan? = null,
    val source: AppDestination? = null,
) : AppDestination
