package pl.cuyer.rusthub.presentation.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The chip ladders the bounded filters offer.
 *
 * Every ceiling here is reported by the server rather than fixed by the app —
 * ranking has been seen at 19,998, group limit at 999,999 — so the ladders are
 * cut against `max` at build time instead of being written out. A rung at or
 * above the ceiling is dropped: it would select every server, which is what
 * having no chip selected already means.
 *
 * Labels arrive already localized rather than through a `StringProvider`,
 * because that is an `expect class` and would put this whole ladder beyond the
 * reach of a common test. The values are unchanged from the sliders these
 * replaced, so a filter saved before the change still reads back onto a chip.
 */
object FilterBuckets {

    /**
     * Round hundreds up to the busiest server the API knows about.
     *
     * Plain numbers rather than "up to 100": the section is already titled with
     * what is being bounded, and a prefix on every chip pushes the row onto a
     * second line for nothing.
     */
    fun playerCount(max: Int): ImmutableList<FilterBucketOption> {
        if (max <= 0) return emptyBuckets()
        return ladder(step = PLAYER_STEP, max = max)
            .map { value -> FilterBucketOption(label = value.toString(), value = value) }
            .toImmutableList()
    }

    /**
     * Named for the sizes players talk in, numbered past the point they stop.
     *
     * Solo, duo and trio are what a server advertises itself as; a four-player
     * limit is just "4". The ceiling is offered last as [noLimit], because on
     * this filter the server-reported maximum is a real answer — it is what an
     * unrestricted server carries — rather than the absence of a filter.
     */
    fun groupLimit(
        max: Int,
        solo: String,
        duo: String,
        trio: String,
        noLimit: String,
    ): ImmutableList<FilterBucketOption> {
        if (max <= 0) return emptyBuckets()
        val named = listOf(solo, duo, trio)
        val sizes = (1..GROUP_LADDER_TOP)
            .filter { it < max }
            .map { size ->
                FilterBucketOption(
                    label = named.getOrNull(size - 1) ?: size.toString(),
                    value = size,
                )
            }
        if (max <= GROUP_LADDER_TOP) return sizes.toImmutableList()
        return (sizes + FilterBucketOption(label = noLimit, value = max)).toImmutableList()
    }

    /**
     * "Top N", widening by roughly the step a player thinks in.
     *
     * Ranking counts up from the best server, so a bound of 500 means the top
     * 500 — the one filter here whose number reads better as a rank than as a
     * limit, which is why [label] formats it rather than printing it bare.
     */
    fun ranking(max: Int, label: (Int) -> String): ImmutableList<FilterBucketOption> {
        if (max <= 0) return emptyBuckets()
        return RANKING_LADDER
            .filter { it < max }
            .map { value -> FilterBucketOption(label = label(value), value = value) }
            .toImmutableList()
    }

    /**
     * Multiples of [step] below [max], capped at [MAX_BUCKETS].
     *
     * The cap is applied to the rungs that survive the ceiling, so a small
     * ceiling gives a short ladder and a huge one gives [MAX_BUCKETS] rungs
     * rather than hundreds.
     */
    private fun ladder(step: Int, max: Int): List<Int> =
        generateSequence(step) { it + step }
            .takeWhile { it < max }
            .take(MAX_BUCKETS)
            .toList()

    private fun emptyBuckets(): ImmutableList<FilterBucketOption> =
        emptyList<FilterBucketOption>().toImmutableList()

    private const val PLAYER_STEP = 100

    /** Past this a group limit stops being a play style and is just a number. */
    private const val GROUP_LADDER_TOP = 6

    /**
     * Chips one row of thumbs can reach. A ceiling in the tens of thousands
     * would otherwise put a hundred of them in the sheet.
     */
    private const val MAX_BUCKETS = 8

    private val RANKING_LADDER = listOf(100, 500, 1_000, 2_500, 5_000, 10_000, 25_000)
}
