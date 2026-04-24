package pl.cuyer.rusthub.domain.model.ads

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdsPolicyTest {
    @Test
    fun keepsAdsDisabledUntilConsentAllowsRequests() {
        val showAds = canShowAds(
            cachedUserSubscribed = false,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(),
            entitlementState = AdsEntitlementState(),
        )

        assertFalse(showAds)
    }

    @Test
    fun keepsAdsDisabledForSubscribedUsers() {
        val showAds = canShowAds(
            cachedUserSubscribed = true,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(
                isInitialized = true,
                canRequestAds = true,
                isSdkReady = true,
            ),
            entitlementState = AdsEntitlementState(
                isResolved = true,
                isSubscribed = true,
            ),
        )

        assertFalse(showAds)
    }

    @Test
    fun respectsRemoteConfigPlacementAndGlobalFlags() {
        val eligibilityState = AdsEligibilityState(
            isInitialized = true,
            canRequestAds = true,
            isSdkReady = true,
        )
        val entitlementState = AdsEntitlementState(
            isResolved = true,
            isSubscribed = false,
        )

        assertFalse(
            canShowAds(
                cachedUserSubscribed = false,
                placementEnabled = false,
                adsEnabled = true,
                eligibilityState = eligibilityState,
                entitlementState = entitlementState,
            ),
        )
        assertFalse(
            canShowAds(
                cachedUserSubscribed = false,
                placementEnabled = true,
                adsEnabled = false,
                eligibilityState = eligibilityState,
                entitlementState = entitlementState,
            ),
        )
        assertTrue(
            canShowAds(
                cachedUserSubscribed = false,
                placementEnabled = true,
                adsEnabled = true,
                eligibilityState = eligibilityState,
                entitlementState = entitlementState,
            ),
        )
    }

    @Test
    fun keepsAdsDisabledUntilEntitlementIsResolved() {
        val showAds = canShowAds(
            cachedUserSubscribed = false,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(
                isInitialized = true,
                canRequestAds = true,
                isSdkReady = true,
            ),
            entitlementState = AdsEntitlementState(
                isResolved = false,
                isSubscribed = false,
            ),
        )

        assertFalse(showAds)
    }

    @Test
    fun keepsAdsDisabledUntilSdkInitializationCompletes() {
        val showAds = canShowAds(
            cachedUserSubscribed = false,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(
                isInitialized = true,
                canRequestAds = true,
                isSdkReady = false,
            ),
            entitlementState = AdsEntitlementState(
                isResolved = true,
                isSubscribed = false,
            ),
        )

        assertFalse(showAds)
    }

    @Test
    fun insertsInlineAdAfterTheFifthOrganicItemWhenListIsEligible() {
        assertEquals(5, inlineAdInsertIndex(organicItemCount = 8, insertAfter = 5))
        assertEquals(5, inlineAdInsertIndex(organicItemCount = 25, insertAfter = 5))
    }

    @Test
    fun doesNotInsertInlineAdForShortListsOrInvalidPositions() {
        assertNull(inlineAdInsertIndex(organicItemCount = 7, insertAfter = 5))
        assertNull(inlineAdInsertIndex(organicItemCount = 8, insertAfter = 0))
        assertNull(inlineAdInsertIndex(organicItemCount = 8, insertAfter = 8))
    }
}
