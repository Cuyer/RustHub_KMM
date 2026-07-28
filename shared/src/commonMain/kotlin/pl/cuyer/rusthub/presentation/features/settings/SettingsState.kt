package pl.cuyer.rusthub.presentation.features.settings

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

@Immutable
data class SettingsState(
    val username: String? = null,
    val showSubscriptionDialog: Boolean = false,
    val provider: AuthProvider? = null,
    val subscribed: Boolean = false,
    val currentPlan: SubscriptionPlan? = null,
    val subscriptionExpiration: String? = null,
    val subscriptionStatus: String? = null,
    val anonymousExpiration: String? = null,
    val isLoading: Boolean = true,
    val isLoggingOut: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val theme: Theme = Theme.SYSTEM,
    val dynamicColors: Boolean = true,
    val useSystemColors: Boolean = true,
    val forceWipeReminders: Boolean = false,
    val currentSubscription: ActiveSubscription? = null,
    val currentUser: User? = null,
    val isConnected: Boolean = true,
    val isRewardedAdReady: Boolean = false,
    val isAdsEntitlementResolved: Boolean = false,
    val isAdSuppressed: Boolean = false,
    val suppressionRemainingSeconds: Int = 0,
) {
    val canWatchRewardedAd: Boolean
        get() = isRewardedAdWatchAllowed(
            currentUser = currentUser,
            isAdsEntitlementResolved = isAdsEntitlementResolved,
            subscribed = subscribed,
            isAdSuppressed = isAdSuppressed,
            isLoggingOut = isLoggingOut,
        )
}

internal fun isRewardedAdWatchAllowed(
    currentUser: User?,
    isAdsEntitlementResolved: Boolean,
    subscribed: Boolean,
    isAdSuppressed: Boolean,
    isLoggingOut: Boolean = false,
): Boolean {
    val hasRequiredUserInfo = currentUser?.let { user ->
        user.provider == AuthProvider.ANONYMOUS || !user.obfuscatedId.isNullOrBlank()
    } == true
    return hasRequiredUserInfo &&
        isAdsEntitlementResolved &&
        !subscribed &&
        !isAdSuppressed &&
        !isLoggingOut
}
