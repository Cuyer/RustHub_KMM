package pl.cuyer.rusthub.presentation.features.settings

import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsRewardedAdEligibilityTest {
    @Test
    fun missingUserBlocksRewardedAd() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = null,
                isAdsEntitlementResolved = true,
                subscribed = false,
                isAdSuppressed = false,
            )
        )
    }

    @Test
    fun unresolvedEntitlementBlocksRewardedAd() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = user(),
                isAdsEntitlementResolved = false,
                subscribed = false,
                isAdSuppressed = false,
            )
        )
    }

    @Test
    fun missingAccountIdentifierBlocksRewardedAdForRegisteredUser() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = user(obfuscatedId = null),
                isAdsEntitlementResolved = true,
                subscribed = false,
                isAdSuppressed = false,
            )
        )
    }

    @Test
    fun blankAccountIdentifierBlocksRewardedAdForRegisteredUser() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = user(obfuscatedId = ""),
                isAdsEntitlementResolved = true,
                subscribed = false,
                isAdSuppressed = false,
            )
        )
    }

    @Test
    fun subscribedUserBlocksRewardedAd() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = user(),
                isAdsEntitlementResolved = true,
                subscribed = true,
                isAdSuppressed = false,
            )
        )
    }

    @Test
    fun activeSuppressionBlocksRewardedAd() {
        assertFalse(
            isRewardedAdWatchAllowed(
                currentUser = user(),
                isAdsEntitlementResolved = true,
                subscribed = false,
                isAdSuppressed = true,
            )
        )
    }

    @Test
    fun resolvedNonSubscribedUserCanWatchRewardedAd() {
        assertTrue(
            isRewardedAdWatchAllowed(
                currentUser = user(),
                isAdsEntitlementResolved = true,
                subscribed = false,
                isAdSuppressed = false,
            )
        )
    }

    private fun user(obfuscatedId: String? = "obfuscated"): User =
        User(
            email = "player@example.com",
            username = "player",
            accessToken = "access",
            refreshToken = "refresh",
            obfuscatedId = obfuscatedId,
            provider = AuthProvider.GOOGLE,
            subscribed = false,
            emailConfirmed = true,
        )
}
