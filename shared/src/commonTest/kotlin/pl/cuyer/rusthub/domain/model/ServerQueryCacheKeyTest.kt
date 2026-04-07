package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ServerQueryCacheKeyTest {
    @Test
    fun normalizesSearchTextForEquivalentQueries() {
        val query = ServerQuery(
            ranking = 100,
            playerCount = 50,
            order = Order.PLAYER_COUNT,
            filter = ServerFilter.FAVOURITES
        )

        val first = query.toCacheKey("  Rustified  ")
        val second = query.toCacheKey("rustified")

        assertEquals(first, second)
    }

    @Test
    fun includesFilterInputsInTheCacheKey() {
        val base = ServerQuery(order = Order.WIPE, filter = ServerFilter.ALL)
        val changed = base.copy(region = Region.EUROPE)

        assertNotEquals(base.toCacheKey(null), changed.toCacheKey(null))
    }
}
