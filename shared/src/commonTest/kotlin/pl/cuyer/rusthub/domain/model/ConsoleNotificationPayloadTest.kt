package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ConsoleNotificationPayloadTest {
    @Test
    fun consoleDeepLinkPreservesIdAndName() {
        assertEquals(
            NotificationDeepLink.ConsoleServer("abc", "Bloodforge"),
            consoleServerDeepLink("abc", "Bloodforge"),
        )
        assertEquals(NotificationDeepLink.ConsoleServer("abc", null), consoleServerDeepLink("abc", null))
    }

    @Test
    fun missingOrBlankConsoleIdHasNoDeepLink() {
        assertNull(consoleServerDeepLink(null, "Bloodforge"))
        assertNull(consoleServerDeepLink("", "Bloodforge"))
        assertNull(consoleServerDeepLink("   ", "Bloodforge"))
    }

    @Test
    fun onlyTheTwoReminderWindowsMapToHours() {
        assertEquals(24, forceWipeReminderHours(1440))
        assertEquals(1, forceWipeReminderHours(60))
        listOf(null, 0, -60, 30, 1441, 120).forEach { minutes ->
            assertNull(forceWipeReminderHours(minutes), "minutes=$minutes")
        }
    }
}
