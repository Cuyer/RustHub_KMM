package pl.cuyer.rusthub.domain.model.ads

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The body of an ad report (App Store guideline 2.5.18).
 *
 * Two things are pinned here. The support inbox has to be able to act on the report
 * without a round trip, so the build it came from is in the body. And nothing that
 * identifies the person sending it may be: the last test is deliberately written
 * against the whole rendered body rather than against the fields of
 * [AdReportContext], because the way that boundary breaks is somebody adding a field
 * and nobody noticing.
 */
class AdReportTest {

    private val context = AdReportContext(
        versionName = "1.8.5",
        versionCode = 185L,
        buildType = "release",
        platform = "Android 34",
        languageTag = "pl",
        occurredAtEpochMillis = 1_757_000_000_000L,
    )

    private val labels = AdReportLabels(
        prompt = "Opisz reklamę i miejsce w aplikacji w którym ją zobaczyłeś.",
    )

    @Test
    fun `the prompt comes first so what the user types is what matters`() {
        val body = adReportBody(context, labels)

        assertTrue(body.startsWith(labels.prompt), "the prompt has to be the first thing read")
        assertTrue(
            body.indexOf(labels.prompt) < body.indexOf("---"),
            "the diagnostics sit below the user's own words",
        )
    }

    @Test
    fun `the build the report came from is in the body`() {
        val body = adReportBody(context, labels)

        assertContains(body, "app: 1.8.5 (185) release")
        assertContains(body, "platform: Android 34")
        assertContains(body, "language: pl")
        assertContains(body, "reported at: 1757000000000")
    }

    @Test
    fun `a debug report says so rather than looking like a real one`() {
        val body = adReportBody(context.copy(buildType = "debug"), labels)

        assertContains(body, "debug")
        assertFalse(body.contains("release"), "a debug build must not report itself as release")
    }

    @Test
    fun `the body carries no personal or account data`() {
        val body = adReportBody(context, labels).lowercase()

        // Whole words, not substrings. The body legitimately says "reported at", and a
        // substring match on a banned "report" would call that a leak; likewise "id"
        // inside "identifier". The point of this test is a field somebody adds later,
        // not a false alarm on the labels that are already here.
        val banned = listOf(
            "email", "mail", "username", "user", "password", "token", "credential",
            "account", "subscription", "purchase", "steam", "steamid", "id", "uuid",
            "obfuscatedid", "device", "ip", "latitude", "longitude", "server",
            "servers", "raid", "favourite", "favourites",
        )
        banned.forEach { word ->
            assertFalse(
                Regex("\\b" + Regex.escape(word) + "\\b").containsMatchIn(body),
                "an ad report must not carry \"$word\"",
            )
        }
    }

    @Test
    fun `the same context always renders the same body`() {
        assertEquals(adReportBody(context, labels), adReportBody(context, labels))
    }
}
