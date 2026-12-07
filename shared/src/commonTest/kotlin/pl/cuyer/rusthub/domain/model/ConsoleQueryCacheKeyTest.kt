package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ConsoleQueryCacheKeyTest {
    @Test
    fun defaultQueryKey() {
        assertEquals(
            "console|tab=ALL|region=|platform=|official=|teamLimit=|pve=|search=|order=DEFAULT",
            ConsoleQuery().toCacheKey(),
        )
    }

    // The favourites-cache LIKE pattern depends on this exact layout.
    @Test
    fun fullQueryKey() {
        assertEquals(
            "console|tab=FAVOURITES|region=EUROPE|platform=PSN|official=true|teamLimit=2|pve=false|search=rusty|order=DEFAULT",
            ConsoleQuery(
                name = "Rusty",
                region = ConsoleRegion.EUROPE,
                platform = ConsolePlatform.PSN,
                official = true,
                teamLimit = 2,
                pve = false,
                tab = ConsoleListTab.FAVOURITES,
            ).toCacheKey(),
        )
    }

    @Test
    fun eachFieldChangesTheKey() {
        val keys = listOf(
            ConsoleQuery(),
            ConsoleQuery(name = "rusty"),
            ConsoleQuery(region = ConsoleRegion.EUROPE),
            ConsoleQuery(platform = ConsolePlatform.PSN),
            ConsoleQuery(official = true),
            ConsoleQuery(teamLimit = 2),
            ConsoleQuery(pve = true),
            ConsoleQuery(tab = ConsoleListTab.FAVOURITES),
            ConsoleQuery(order = ConsoleOrder.RECOMMENDED),
        ).map { it.toCacheKey() }

        assertEquals(keys.size, keys.toSet().size, keys.joinToString("\n"))
    }

    @Test
    fun searchIsTrimmedAndLowercased() {
        assertEquals(
            ConsoleQuery(name = "rusty").toCacheKey(),
            ConsoleQuery(name = "  Rusty ").toCacheKey(),
        )
    }
}
