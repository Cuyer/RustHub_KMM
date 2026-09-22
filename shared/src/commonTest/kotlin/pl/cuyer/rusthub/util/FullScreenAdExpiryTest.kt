package pl.cuyer.rusthub.util

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FullScreenAdExpiryTest {

    private val loadedAt = 1_800_000_000_000L

    @Test
    fun aCreativeIsFreshUntilTheDeadline() {
        assertFalse(isFullScreenAdExpired(loadedAt, nowMs = loadedAt))
        assertFalse(isFullScreenAdExpired(loadedAt, nowMs = loadedAt + FULL_SCREEN_AD_TTL_MS - 1L))
    }

    @Test
    fun aCreativeExpiresAtTheDeadline() {
        assertTrue(isFullScreenAdExpired(loadedAt, nowMs = loadedAt + FULL_SCREEN_AD_TTL_MS))
    }

    @Test
    fun theDeadlineComesBeforeAdMobsHour() {
        assertTrue(FULL_SCREEN_AD_TTL_MS < 60L * 60L * 1000L)
    }

    @Test
    fun aClockSetBackPastTheLoadCountsAsExpired() {
        assertTrue(isFullScreenAdExpired(loadedAt, nowMs = loadedAt - 1L))
    }
}
