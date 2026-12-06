package pl.cuyer.rusthub.util

import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.w3c.dom.Element
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console_wipe_notification_body
import pl.cuyer.rusthub.console_wipe_notification_title
import pl.cuyer.rusthub.force_wipe_notification_body
import pl.cuyer.rusthub.force_wipe_notification_in_hours
import pl.cuyer.rusthub.wipe_notification_body
import pl.cuyer.rusthub.domain.model.NotificationType
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NotificationPresenterTest {
    private val strings = mockk<StringProvider>()

    init {
        every { strings.get(any<StringResource>(), *anyVararg()) } answers {
            val res = firstArg<StringResource>()
            val args = (it.invocation.args[1] as Array<*>).joinToString(",")
            "${res.key()}($args)"
        }
        every { strings.getPlural(any<PluralsResource>(), any(), *anyVararg()) } answers {
            val res = firstArg<PluralsResource>()
            val args = (it.invocation.args[2] as Array<*>).joinToString(",")
            "${res.key()}[${secondArg<Int>()}]($args)"
        }
    }

    // Identity, not equality: host tests merge no resources, so every generated
    // resource carries id 0 and `==` would match them all. Each accessor is a lazy singleton.
    private fun StringResource.key() = when {
        this === SharedRes.strings.console_wipe_notification_body -> "console_body"
        this === SharedRes.strings.console_wipe_notification_title -> "console_title"
        this === SharedRes.strings.force_wipe_notification_body -> "force_body"
        this === SharedRes.strings.wipe_notification_body -> "wipe_body"
        else -> "other"
    }

    private fun PluralsResource.key() =
        if (this === SharedRes.plurals.force_wipe_notification_in_hours) "force_hours" else "other"

    private fun body(type: NotificationType, name: String, minutes: Int? = null) = notificationBody(
        type = type,
        name = name,
        timestamp = "2026-12-06T18:00:00Z",
        minutes = minutes,
        strings = strings,
        clockTime = { "19:00" },
    )

    @Test
    fun consoleWipeUsesItsOwnLocalizedTitleAndBodyWithoutAClockTime() {
        assertEquals("console_title()", notificationTitle(NotificationType.ConsoleWipe, strings))
        assertEquals("console_body(Bloodforge)", body(NotificationType.ConsoleWipe, "Bloodforge"))
    }

    @Test
    fun forceWipeWindowsUseTheWholeLocalizedPluralSentence() {
        assertEquals("force_hours[24](24)", body(NotificationType.ForceWipe, "24h", minutes = 1440))
        assertEquals("force_hours[1](1)", body(NotificationType.ForceWipe, "1h", minutes = 60))
        // The English duration never gets dropped into a translated sentence.
        verify(exactly = 0) { strings.get(match { it === SharedRes.strings.force_wipe_notification_body }, *anyVararg()) }
    }

    @Test
    fun unsupportedMinutesFallBackToTheOldBodyAndTheNeutralName() {
        listOf(null, 0, -60, 30, 1441).forEach { minutes ->
            assertEquals("force_body(24h)", body(NotificationType.ForceWipe, "24h", minutes = minutes), "minutes=$minutes")
        }
    }

    @Test
    fun pcWipeKeepsItsLocalClockTime() {
        assertEquals("wipe_body(Rustoria,19:00)", body(NotificationType.Wipe, "Rustoria"))
    }

    @Test
    fun everyLocaleHasTheForceWipePluralWithItsCategories() {
        val expected = mapOf(
            "base" to setOf("one", "other"),
            "de" to setOf("one", "other"),
            "es" to setOf("one", "other"),
            "fr" to setOf("one", "other"),
            "pt" to setOf("one", "other"),
            "pl" to setOf("one", "few", "many", "other"),
            "ru" to setOf("one", "few", "many", "other"),
            "uk" to setOf("one", "few", "many", "other"),
        )
        expected.forEach { (locale, categories) ->
            val items = pluralItems(locale, "force_wipe_notification_in_hours")
            assertEquals(categories, items.keys, locale)
            items.values.forEach { text -> assertTrue("%s" in text, "$locale: $text") }
        }
        val english = pluralItems("base", "force_wipe_notification_in_hours")
        assertTrue(english.getValue("one").contains("hour") && !english.getValue("one").contains("hours"))
        assertTrue(english.getValue("other").contains("hours"))
        val polish = pluralItems("pl", "force_wipe_notification_in_hours")
        assertNotEquals(polish.getValue("one"), polish.getValue("few"))
        assertNotEquals(polish.getValue("few"), polish.getValue("many"))
        assertFalse(polish.values.any { "hour" in it })
    }

    @Test
    fun everyLocaleHasTheConsoleNotificationCopy() {
        listOf("base", "de", "es", "fr", "pt", "pl", "ru", "uk").forEach { locale ->
            val keys = stringKeys(locale)
            assertTrue("console_wipe_notification_title" in keys, locale)
            assertTrue("console_wipe_notification_body" in keys, locale)
        }
    }

    private fun resources(locale: String, file: String): Element {
        val path = File("src/commonMain/moko-resources/$locale/$file")
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(path).documentElement
    }

    private fun pluralItems(locale: String, name: String): Map<String, String> {
        val plurals = resources(locale, "plurals.xml").getElementsByTagName("plural")
        val plural = (0 until plurals.length).map { plurals.item(it) as Element }
            .single { it.getAttribute("name") == name }
        val items = plural.getElementsByTagName("item")
        return (0 until items.length).associate {
            val item = items.item(it) as Element
            item.getAttribute("quantity") to item.textContent
        }
    }

    private fun stringKeys(locale: String): Set<String> {
        val nodes = resources(locale, "strings.xml").getElementsByTagName("string")
        return (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("name") }.toSet()
    }
}
