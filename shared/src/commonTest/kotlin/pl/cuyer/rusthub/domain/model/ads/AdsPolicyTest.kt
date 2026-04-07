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
            isSubscribed = false,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(),
        )

        assertFalse(showAds)
    }

    @Test
    fun keepsAdsDisabledForSubscribedUsers() {
        val showAds = canShowAds(
            isSubscribed = true,
            placementEnabled = true,
            adsEnabled = true,
            eligibilityState = AdsEligibilityState(
                isInitialized = true,
                canRequestAds = true,
            ),
        )

        assertFalse(showAds)
    }

    @Test
    fun respectsRemoteConfigPlacementAndGlobalFlags() {
        val eligibilityState = AdsEligibilityState(
            isInitialized = true,
            canRequestAds = true,
        )

        assertFalse(
            canShowAds(
                isSubscribed = false,
                placementEnabled = false,
                adsEnabled = true,
                eligibilityState = eligibilityState,
            ),
        )
        assertFalse(
            canShowAds(
                isSubscribed = false,
                placementEnabled = true,
                adsEnabled = false,
                eligibilityState = eligibilityState,
            ),
        )
        assertTrue(
            canShowAds(
                isSubscribed = false,
                placementEnabled = true,
                adsEnabled = true,
                eligibilityState = eligibilityState,
            ),
        )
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

