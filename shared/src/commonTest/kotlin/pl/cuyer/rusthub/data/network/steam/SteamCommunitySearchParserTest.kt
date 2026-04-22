package pl.cuyer.rusthub.data.network.steam

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SteamCommunitySearchParserTest {
    @Test
    fun parsesMiniProfileIdsAsSteamIds() {
        val html = """
            <div class="search_row">
                <div data-miniprofile="1167359974"></div>
            </div>
        """.trimIndent()

        assertEquals(
            listOf("76561199127625702"),
            SteamCommunitySearchParser.parseSteamIds(html),
        )
    }

    @Test
    fun deduplicatesIdsAndPreservesOrder() {
        val html = """
            <div data-miniprofile="2"></div>
            <div data-miniprofile="1"></div>
            <div data-miniprofile="2"></div>
        """.trimIndent()

        assertEquals(
            listOf("76561197960265730", "76561197960265729"),
            SteamCommunitySearchParser.parseSteamIds(html),
        )
    }

    @Test
    fun limitsParsedIds() {
        val html = (1..25)
            .joinToString(separator = "\n") { """<div data-miniprofile="$it"></div>""" }

        val ids = SteamCommunitySearchParser.parseSteamIds(html)

        assertEquals(20, ids.size)
        assertEquals("76561197960265748", ids.last())
    }

    @Test
    fun ignoresMalformedHtml() {
        val html = """
            <div data-miniprofile="not-a-number"></div>
            <div data-miniprofile=""></div>
        """.trimIndent()

        assertEquals(emptyList(), SteamCommunitySearchParser.parseSteamIds(html))
    }

    @Test
    fun parsesSessionIdFromSearchPage() {
        val html = """<script>g_sessionID = "abc123";</script>"""

        assertEquals("abc123", SteamCommunitySearchParser.parseSessionId(html))
        assertNull(SteamCommunitySearchParser.parseSessionId("<html></html>"))
    }
}
