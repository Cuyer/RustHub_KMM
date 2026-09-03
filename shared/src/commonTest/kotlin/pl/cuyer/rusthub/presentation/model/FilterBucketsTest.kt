package pl.cuyer.rusthub.presentation.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The ladders are cut against a ceiling the server reports, so the cases that
 * matter are the real ones: ranking has been seen at 19,998, player count at
 * 620 and group limit at 999,999.
 */
class FilterBucketsTest {

    @Test
    fun playerCountOffersEveryHundredBelowTheCeiling() {
        val buckets = FilterBuckets.playerCount(620)

        assertEquals(listOf(100, 200, 300, 400, 500, 600), buckets.map { it.value })
        assertEquals(listOf("100", "200", "300", "400", "500", "600"), buckets.map { it.label })
    }

    /** A rung level with the ceiling selects every server, which is no filter. */
    @Test
    fun aRungAtTheCeilingIsDropped() {
        assertEquals(listOf(100, 200, 300, 400), FilterBuckets.playerCount(500).map { it.value })
        assertEquals(listOf(100), ranking(500).map { it.value })
    }

    @Test
    fun groupLimitNamesTheSmallSizesAndOffersTheCeilingAsNoLimit() {
        val buckets = groupLimit(999_999)

        assertEquals(listOf(1, 2, 3, 4, 5, 6, 999_999), buckets.map { it.value })
        assertEquals(
            listOf("Solo", "Duo", "Trio", "4", "5", "6", "No limit"),
            buckets.map { it.label },
        )
    }

    /** A server-reported limit inside the ladder needs no "no limit" rung. */
    @Test
    fun aSmallGroupCeilingStopsAtTheCeiling() {
        assertEquals(listOf(1, 2, 3), groupLimit(4).map { it.value })
    }

    @Test
    fun rankingReadsAsATopN() {
        val buckets = ranking(19_998)

        assertEquals(listOf(100, 500, 1_000, 2_500, 5_000, 10_000), buckets.map { it.value })
        assertEquals("Top 100", buckets.first().label)
    }

    /** Nothing to bound means nothing to offer, rather than a chip reading "0". */
    @Test
    fun anAbsentCeilingOffersNoChips() {
        assertTrue(FilterBuckets.playerCount(0).isEmpty())
        assertTrue(groupLimit(0).isEmpty())
        assertTrue(ranking(0).isEmpty())
    }

    /** Every ladder stays inside a couple of chip rows whatever the ceiling. */
    @Test
    fun noLadderGrowsWithoutBound() {
        listOf(1_000, 100_000, Int.MAX_VALUE).forEach { ceiling ->
            assertTrue(FilterBuckets.playerCount(ceiling).size <= 8, "players at $ceiling")
            assertTrue(groupLimit(ceiling).size <= 8, "groups at $ceiling")
            assertTrue(ranking(ceiling).size <= 8, "ranking at $ceiling")
        }
    }

    private fun groupLimit(max: Int) = FilterBuckets.groupLimit(
        max = max,
        solo = "Solo",
        duo = "Duo",
        trio = "Trio",
        noLimit = "No limit",
    )

    private fun ranking(max: Int) = FilterBuckets.ranking(max) { "Top $it" }
}
