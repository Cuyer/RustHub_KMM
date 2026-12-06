package pl.cuyer.rusthub.presentation.model

import io.mockk.every
import io.mockk.mockk
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console_last_wipe_not_seen
import pl.cuyer.rusthub.days_ago
import pl.cuyer.rusthub.util.StringProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class ConsoleServerUiMapperTest {
    private val strings = mockk<StringProvider>()
    private val now = Instant.parse("2026-12-08T12:00:00Z")

    @Test
    fun nullLastWipeFormatsNotSeenYet() {
        every { strings.get(SharedRes.strings.console_last_wipe_not_seen) } returns "No wipe detected yet"

        assertEquals("No wipe detected yet", formatConsoleLastWipe(null, now, strings))
    }

    @Test
    fun wipeTwoDaysAgoUsesExistingDaysPlural() {
        every { strings.getPlural(SharedRes.plurals.days_ago, 2, 2L) } returns "2 days ago"

        assertEquals("2 days ago", formatConsoleLastWipe(now - 2.days, now, strings))
    }

    @Test
    fun retainedServerIsStaleAtExactlyTwentyFourHours() {
        assertFalse(isConsoleServerNoLongerListed(null, now))
        assertFalse(isConsoleServerNoLongerListed(now - 23.hours, now))
        assertTrue(isConsoleServerNoLongerListed(now - 24.hours, now))
    }
}
