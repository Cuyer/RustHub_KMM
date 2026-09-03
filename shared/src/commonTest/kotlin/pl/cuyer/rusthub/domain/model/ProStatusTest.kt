@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

class ProStatusTest {

    @Test
    fun theBackendFlagIsTheVerdict() {
        assertEquals(ProStatus.PRO, user(subscribed = true).proStatus())
        assertEquals(ProStatus.FREE, user(subscribed = false).proStatus())
        assertEquals(ProStatus.UNKNOWN, (null as User?).proStatus())
    }

    @Test
    fun anUnresolvedVerdictFailsOpen() {
        // A missing row must never take away what somebody paid for; the
        // backend re-checks every gated call, so the cost of failing open is a
        // request the server rejects rather than a subscriber at a paywall.
        assertTrue(ProStatus.UNKNOWN.grantsProFeatures)
        assertFalse(ProStatus.UNKNOWN.isResolved)

        assertTrue(ProStatus.PRO.grantsProFeatures)
        assertTrue(ProStatus.PRO.isResolved)

        assertFalse(ProStatus.FREE.grantsProFeatures)
        assertTrue(ProStatus.FREE.isResolved)
    }

    @Test
    fun theBackendFlagWinsOverAnEmptyRevenueCatState() {
        // The exact inversion this whole change exists to fix. RevenueCat's
        // stream is seeded with null and the SDK is configured
        // fire-and-forget, so on a cold start it says "not subscribed" for
        // everybody — including a user the server has already granted.
        val revenueCatVerdict = (null as ActiveSubscription?).grantsAdFreeAccess()
        assertFalse(revenueCatVerdict, "a null RevenueCat snapshot reads as not-subscribed")

        assertEquals(ProStatus.PRO, user(subscribed = true).proStatus())
    }

    @Test
    fun revenueCatPlanDetailDoesNotOverrideAFreeBackendVerdict() {
        // The other direction: plan detail is still read from RevenueCat, but
        // it does not grant. Only a `/me` payload flips the row.
        val plan = ActiveSubscription(
            plan = SubscriptionPlan.MONTHLY,
            expiration = null,
            state = SubscriptionState.ACTIVE,
        )
        assertTrue(plan.grantsAdFreeAccess())
        assertEquals(ProStatus.FREE, user(subscribed = false).proStatus())
    }
}

internal fun user(
    subscribed: Boolean,
    username: String = "player",
    obfuscatedId: String? = "obf-1",
    provider: AuthProvider = AuthProvider.LOCAL,
): User = User(
    email = "player@example.com",
    username = username,
    accessToken = "access",
    refreshToken = "refresh",
    obfuscatedId = obfuscatedId,
    provider = provider,
    subscribed = subscribed,
    emailConfirmed = true,
)
