package pl.cuyer.rusthub.notification

import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RustHubFirebaseMessagingServiceTest {
    private val timestamp = "2026-12-06T18:00:00Z"

    @Test
    fun consoleWipeShowsTheServerAndOpensItsDetails() {
        val data = mapOf("type" to "ConsoleWipe", "name" to "Bloodforge", "timestamp" to timestamp, "consoleServerId" to "abc")
        assertEquals(NotificationType.ConsoleWipe, data.notificationType())
        assertEquals(
            WipeNotification("Bloodforge", timestamp, NotificationDeepLink.ConsoleServer("abc", "Bloodforge")),
            data.toWipeNotification(NotificationType.ConsoleWipe),
        )
    }

    @Test
    fun blankConsoleIdStillAlertsButOpensTheAppWithoutDetails() {
        val data = mapOf("type" to "ConsoleWipe", "name" to "Bloodforge", "timestamp" to timestamp, "consoleServerId" to " ")
        assertEquals(
            WipeNotification("Bloodforge", timestamp, deepLink = null),
            data.toWipeNotification(NotificationType.ConsoleWipe),
        )
    }

    @Test
    fun consoleWipeWithoutNameOrTimestampPostsNothing() {
        assertNull(mapOf("type" to "ConsoleWipe", "timestamp" to timestamp).toWipeNotification(NotificationType.ConsoleWipe))
        assertNull(mapOf("type" to "ConsoleWipe", "name" to "B").toWipeNotification(NotificationType.ConsoleWipe))
    }

    @Test
    fun unknownTypeIsIgnored() {
        assertNull(mapOf("type" to "SomethingNew", "name" to "x").notificationType())
        assertNull(emptyMap<String, String>().notificationType())
    }

    @Test
    fun forceWipeCarriesMinutesOnlyWhenNumeric() {
        fun minutesOf(raw: String?) = buildMap {
            put("type", "ForceWipe"); put("name", "24h"); put("timestamp", timestamp)
            raw?.let { put("minutes", it) }
        }.toWipeNotification(NotificationType.ForceWipe)
        assertEquals(WipeNotification("24h", timestamp, NotificationDeepLink.Servers, minutes = 1440), minutesOf("1440"))
        assertEquals(WipeNotification("24h", timestamp, NotificationDeepLink.Servers, minutes = null), minutesOf("soon"))
        // A pre-v2 broadcast still opens the server list.
        assertEquals(WipeNotification("24h", timestamp, NotificationDeepLink.Servers, minutes = null), minutesOf(null))
    }

    @Test
    fun pcWipeKeepsItsServerDeepLink() {
        val data = mapOf("type" to "Wipe", "name" to "Rustoria", "timestamp" to timestamp, "serverId" to "42")
        assertEquals(
            WipeNotification("Rustoria", timestamp, NotificationDeepLink.Server(42, "Rustoria")),
            data.toWipeNotification(NotificationType.Wipe),
        )
    }
}
