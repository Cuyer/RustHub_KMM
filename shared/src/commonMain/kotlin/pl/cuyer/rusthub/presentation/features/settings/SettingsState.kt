package pl.cuyer.rusthub.presentation.features.settings

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.presentation.model.AnonymousAccountStatus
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
    /**
     * Replaces a `String?` that was formatted from the access token's `exp` claim.
     * Three states, because "not yet known" is genuinely distinct from "expires in
     * N days" and from "saved" - and conflating the first two is what made the UI
     * tell permanent accounts they were about to be deleted.
     */
    val anonymousAccountStatus: AnonymousAccountStatus = AnonymousAccountStatus.Unknown,
    val isLoading: Boolean = true,
    val isLoggingOut: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val theme: Theme = Theme.SYSTEM,
    val dynamicColors: Boolean = false,
    val useSystemColors: Boolean = true,
    val forceWipeReminders: Boolean = false,
    /** Whether this device can pin the force-wipe widget (Android launchers only). */
    val isWidgetSupported: Boolean = false,
    val currentSubscription: ActiveSubscription? = null,
    val currentUser: User? = null,
    val isConnected: Boolean = true,
    val isAdsEntitlementResolved: Boolean = false,
    val isAdSuppressed: Boolean = false,
    val suppressionRemainingSeconds: Int = 0,
    /** True while the "Remove ads" row waits for an on-demand rewarded load. */
    val isFindingAd: Boolean = false,
    /**
     * Whether the logout affordance may be shown at all.
     *
     * Defaults to `false` so the safe value is the one that survives every path that
     * forgets to set it. An anonymous account is `anon-<UUID>` with no email, no
     * password and no external subject, so logging out nulls the only credential
     * that could ever reach it again: the row survives, unreachable, holding that
     * user's favourites, subscriptions and RevenueCat identity. Guests are offered
     * Delete instead, which actually releases those.
     *
     * Note the contrast with [provider], which defaults to `null` and therefore
     * fails *open* - the reason this is a separate field rather than a computed one.
     */
    val canLogout: Boolean = false,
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
