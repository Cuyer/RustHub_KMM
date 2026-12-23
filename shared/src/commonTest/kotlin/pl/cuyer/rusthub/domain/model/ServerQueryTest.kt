package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerQueryTest {
    private val default = ServerQuery.Default

    @Test
    fun theListOpensOnTheTop500ByLatestWipe() {
        assertEquals(500, default.asRequestedFor(null).ranking)
        assertEquals(500, default.asRequestedFor("  ").ranking)
        // No order is the backend's own default: the latest wipe first.
        assertEquals(emptyList(), default.orders)
    }

    @Test
    fun aSearchByNameLooksPastTheTop500() {
        assertNull(default.asRequestedFor("rusty").ranking)
        assertEquals(100, default.copy(ranking = 100).asRequestedFor("rusty").ranking)
    }

    @Test
    fun followedServersShowWhateverTheirRank() {
        listOf(ServerFilter.FAVOURITES, ServerFilter.SUBSCRIBED).forEach { tab ->
            assertNull(default.copy(filter = tab).asRequestedFor(null).ranking)
            assertNull(ServerQuery(ranking = 100, filter = tab).asRequestedFor(null).ranking)
        }
    }

    @Test
    fun onlyTheRankingCapIsLifted() {
        val picked = default.copy(region = Region.EUROPE, filter = ServerFilter.FAVOURITES)
        assertEquals(picked.copy(ranking = null), picked.asRequestedFor("rusty"))
    }
}
