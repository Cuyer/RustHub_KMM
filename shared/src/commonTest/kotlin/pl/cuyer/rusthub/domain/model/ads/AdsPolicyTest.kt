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
    fun hidesDetailAdSlotStateWhenAdsAreBlocked() {
        val slotState = NativeAdSlotState(
            activeAdId = "active-ad",
            isLoading = true,
        )

        assertNull(visibleAdSlotState(canShow = false, slotState = slotState))
    }

    @Test
    fun exposesDetailAdSlotStateWhenAdsCanShow() {
        val slotState = NativeAdSlotState(isLoading = true)

        assertEquals(
            slotState,
            visibleAdSlotState(canShow = true, slotState = slotState),
        )
    }

    @Test
    fun rendersInlineAdSlotWhileRequestIsLoading() {
        assertTrue(
            shouldRenderInlineAdSlot(
                canRequest = true,
                hasFailed = true,
                isLoading = true,
                hasActiveSlots = false,
            ),
        )
    }

    @Test
    fun keepsInlineAdSlotVisibleWhileRefreshTemporarilyBlocksRequests() {
        assertTrue(
            shouldRenderInlineAdSlot(
                canRequest = false,
                hasFailed = false,
                isLoading = false,
                hasActiveSlots = true,
            ),
        )
    }

    @Test
    fun keepsInlineAdPlaceholderVisibleWhileRequestIsAlreadyLoading() {
        assertTrue(
            shouldRenderInlineAdSlot(
                canRequest = false,
                hasFailed = false,
                isLoading = true,
                hasActiveSlots = false,
            ),
        )
    }

    @Test
    fun hidesInlineAdSlotWhenRequestsAreBlockedAndNothingCanRender() {
        assertFalse(
            shouldRenderInlineAdSlot(
                canRequest = false,
                hasFailed = false,
                isLoading = false,
                hasActiveSlots = false,
            ),
        )
    }

    @Test
    fun keepsInlineAdSlotVisibleAfterTerminalFailureForBannerFallback() {
        // When native fails terminally the slot stays visible so the banner
        // fallback composable can occupy the reserved space in the feed.
        assertTrue(
            shouldRenderInlineAdSlot(
                canRequest = true,
                hasFailed = true,
                isLoading = false,
                hasActiveSlots = false,
            ),
        )
    }

    @Test
    fun keepsInlineAdSlotVisibleWhenFailedWarmupHasActiveAd() {
        assertTrue(
            shouldRenderInlineAdSlot(
                canRequest = true,
                hasFailed = true,
                isLoading = false,
                hasActiveSlots = true,
            ),
        )
    }

    @Test
    fun decodesRemoteAdPolicyJsonWithoutFallingBackToDefaults() {
        val policy = decodeAdRemotePolicy(
            """
                {
                  "feed": {
                    "inline": {
                      "insertAfter": 4,
                      "interval": 10,
                      "maxCount": 4
                    },
                    "native": {
                      "targetPoolSize": 4,
                      "maxAdsPerLoad": 2,
                      "cacheTtlMinutes": 50,
                      "startMuted": true
                    }
                  },
                  "detail": {
                    "native": {
                      "targetPoolSize": 1,
                      "maxAdsPerLoad": 1,
                      "cacheTtlMinutes": 50,
                      "startMuted": true
                    }
                  }
                }
            """.trimIndent(),
        )

        assertEquals(4, policy.feed.inline.insertAfter)
        assertEquals(10, policy.feed.inline.interval)
        assertEquals(4, policy.feed.inline.maxCount)
        assertEquals(4, policy.feed.native.targetPoolSize)
        assertEquals(2, policy.feed.native.maxAdsPerLoad)
    }

    @Test
    fun resolvesRemoteInlinePolicyWithoutClampingInsertPositionToMinimumOrganicCount() {
        val policy = InlineAdPolicy(
            insertAfter = 4,
            interval = 10,
            maxCount = 4,
        )

        assertEquals(4, policy.resolvedInsertAfter())
        assertEquals(10, policy.resolvedInterval())
        assertEquals(4, policy.resolvedMaxCount())
    }

    @Test
    fun insertsInlineAdAfterTheFifthOrganicItemWhenListIsEligible() {
        assertEquals(5, inlineAdInsertIndex(organicItemCount = 8, insertAfter = 5))
        assertEquals(5, inlineAdInsertIndex(organicItemCount = 25, insertAfter = 5))
    }

    @Test
    fun allowsInlineAdAfterFourthOrganicItemWhenRemotePolicyRequestsIt() {
        assertEquals(
            listOf(4, 15, 26),
            inlineAdInsertIndices(
                organicItemCount = 25,
                firstAfter = 4,
                intervalN = 10,
                maxAds = 4,
            ),
        )
    }

    @Test
    fun doesNotInsertInlineAdForShortListsOrInvalidPositions() {
        assertNull(
            inlineAdInsertIndex(
                organicItemCount = MIN_INLINE_AD_ORGANIC_ITEMS - 1,
                insertAfter = 5,
            ),
        )
        assertNull(inlineAdInsertIndex(organicItemCount = 8, insertAfter = 0))
        assertNull(inlineAdInsertIndex(organicItemCount = 8, insertAfter = 8))
    }

    @Test
    fun multiPositionRequiresMinimumOrganicItems() {
        assertEquals(
            emptyList(),
            inlineAdInsertIndices(
                organicItemCount = MIN_INLINE_AD_ORGANIC_ITEMS - 1,
                firstAfter = 5,
                intervalN = 5,
                maxAds = 3,
            ),
        )
    }

    @Test
    fun multiPositionReturnsSingleSlotWhenIntervalIsZero() {
        assertEquals(
            listOf(5),
            inlineAdInsertIndices(
                organicItemCount = 25,
                firstAfter = 5,
                intervalN = 0,
                maxAds = 3,
            ),
        )
    }

    @Test
    fun multiPositionSpacesAdsByIntervalAccountingForPriorAds() {
        // organic items: 50, firstAfter=8, interval=12, max=3
        // First ad sits at display 8 (after 8 organic items).
        // Second ad: 8 + 12 = 20 organic items consumed, +1 prior ad = display 21.
        // Third ad: 20 + 12 = 32 organic items consumed, +2 prior ads = display 34.
        assertEquals(
            listOf(8, 21, 34),
            inlineAdInsertIndices(
                organicItemCount = 50,
                firstAfter = 8,
                intervalN = 12,
                maxAds = 3,
            ),
        )
    }

    @Test
    fun multiPositionStopsBeforeListEnd() {
        // organic items: 22, firstAfter=8, interval=12, max=3
        // First ad at display 8, second would require 20 organic consumed (still in range).
        // Third would need 32 organic consumed → exceeds 22, so stop at two ads.
        assertEquals(
            listOf(8, 21),
            inlineAdInsertIndices(
                organicItemCount = 22,
                firstAfter = 8,
                intervalN = 12,
                maxAds = 3,
            ),
        )
    }

    @Test
    fun multiPositionRespectsMaxAdsCap() {
        assertEquals(
            emptyList(),
            inlineAdInsertIndices(
                organicItemCount = 50,
                firstAfter = 8,
                intervalN = 12,
                maxAds = 0,
            ),
        )
        assertEquals(
            listOf(8),
            inlineAdInsertIndices(
                organicItemCount = 50,
                firstAfter = 8,
                intervalN = 12,
                maxAds = 1,
            ),
        )
    }

    @Test
    fun multiPositionRejectsInvalidFirstAfter() {
        assertEquals(
            emptyList(),
            inlineAdInsertIndices(
                organicItemCount = 25,
                firstAfter = 0,
                intervalN = 12,
                maxAds = 3,
            ),
        )
        assertEquals(
            emptyList(),
            inlineAdInsertIndices(
                organicItemCount = 25,
                firstAfter = 25,
                intervalN = 12,
                maxAds = 3,
            ),
        )
    }
}
