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
            orders = listOf(Order.PLAYER_COUNT),
            filter = ServerFilter.FAVOURITES
        )

        val first = query.toCacheKey("  Rustified  ")
        val second = query.toCacheKey("rustified")

        assertEquals(first, second)
    }

    @Test
    fun includesFilterInputsInTheCacheKey() {
        val base = ServerQuery(orders = listOf(Order.WIPE), filter = ServerFilter.ALL)
        val changed = base.copy(region = Region.EUROPE)

        assertNotEquals(base.toCacheKey(null), changed.toCacheKey(null))
    }

    @Test
    fun sortPriorityChangesTheCacheKey() {
        val rankFirst = ServerQuery(orders = listOf(Order.RANK, Order.PLAYER_COUNT))
        val playersFirst = ServerQuery(orders = listOf(Order.PLAYER_COUNT, Order.RANK))

        assertNotEquals(rankFirst.toCacheKey(null), playersFirst.toCacheKey(null))
    }

    @Test
    fun verifiedChangesTheCacheKey() {
        val base = ServerQuery(official = true)
        assertNotEquals(base.toCacheKey(null), base.copy(verified = true).toCacheKey(null))
    }
}
