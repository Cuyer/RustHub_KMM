package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneOutcome
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A tie is decided by planting order, not by a dice roll.
 *
 * The game walks a plant's neighbours once, keeping a running best it only
 * replaces on a **strict** improvement:
 *
 * ```csharp
 * float num = (neighbourWeights[(int)type].Weighting += crossBreedingWeight);
 * if (num > dominant.Weighting) { dominant.Weighting = num; dominant.GeneType = type; }
 * ```
 *
 * So of two genes that finish level, the one that got there first is the one
 * that lands. There is no `Random` anywhere in `GrowableGenetics`.
 *
 * These tests pin the ordering against a reimplementation of that loop rather
 * than against the planner's own arithmetic, so they check the rule and not the
 * transcription of it.
 */
class PlantingOrderTest {

    private val planner = PlantingOrderPlanner()

    // ------------------------------------------------------ when there is one

    /**
     * The headline case: two clones each, one gene apiece, level on every slot.
     *
     * Every slot ties at 6, which beats any middle plant, so all six roll — and
     * all six go to whichever pair goes in the ground first.
     */
    @Test
    fun aTiedRoundIsSettledByWhicheverDonorGoesInFirst() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 2, "YYYYYY" to 2),
        )

        val order = assertNotNull(planner.order(step))

        assertEquals(Gene.SLOTS, order.decidedSlots)
        assertEquals(Gene.SLOTS, order.tiedSlots)
        assertTrue(order.settlesEverything)
        assertTrue(order.isWorthShowing)
        // The last `GGGGGG` has to be in the ground before the last `YYYYYY`,
        // which is the whole of the rule.
        assertTrue(
            order.plants.indexOfLast { it.symbols == "GGGGGG" } <
                order.plants.indexOfLast { it.symbols == "YYYYYY" }
        )
        assertEquals(listOf("GGGGGG", "YYYYYY"), order.plants.map { it.symbols }.distinct())
    }

    /** Aiming at the other gene reverses the order, rather than repeating it. */
    @Test
    fun aimingAtTheOtherGeneReversesTheOrder() {
        val donors = listOf("GGGGGG" to 2, "YYYYYY" to 2)
        val outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) }

        val forGrowth = assertNotNull(planner.order(step("GGGGGG", outcome, donors)))
        val forYield = assertNotNull(planner.order(step("YYYYYY", outcome, donors)))

        assertEquals(Gene.SLOTS, forGrowth.decidedSlots)
        assertEquals(Gene.SLOTS, forYield.decidedSlots)
        assertEquals("GGGGGG", forGrowth.plants.first().symbols)
        assertEquals("YYYYYY", forYield.plants.first().symbols)
    }

    /**
     * The order a plan actually needs: one gene wanted here, another there.
     *
     * `GGGYYY` and `YYYGGG` tie on all six slots, and a `GGGYYY` result needs
     * the first three to go one way and the last three the other. One donor
     * supplies both, so an order exists — and the planner has to find it rather
     * than assume it.
     */
    @Test
    fun oneOrderCanSettleSlotsThatWantDifferentGenes() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGYYY" to 2, "YYYGGG" to 2),
        )

        val order = assertNotNull(planner.order(step))

        assertEquals(Gene.SLOTS, order.decidedSlots)
        assertEquals("GGGYYY", order.plants.first().symbols)
    }

    /**
     * Where no order can win everything, the count is the truth rather than the
     * hope. `GGGGGG` supplies slots 0-2 and `YYYYYY` supplies 3-5, but both
     * carry the same gene in all six, so whichever goes first takes all six.
     */
    @Test
    fun anUnwinnableTieIsCountedHonestly() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 2, "YYYYYY" to 2),
        )

        val order = assertNotNull(planner.order(step))

        assertEquals(Gene.SLOTS, order.tiedSlots)
        assertEquals(Gene.SLOTS / 2, order.decidedSlots)
        assertFalse(order.settlesEverything)
        // And therefore not shown. Half-settling is not a better gamble — under
        // the order reading it is a different certainty, and the one it lands on
        // here is not on target at all.
        assertFalse(order.isWorthShowing)
    }

    // --------------------------------------------------- when there is not one

    @Test
    fun aRoundThatResolvesOutrightNeedsNoOrder() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH) },
            donors = listOf("GGGGGG" to 2, "YYYYYY" to 1),
        )

        assertNull(planner.order(step))
    }

    @Test
    fun aSingleDonorHasNoOrderToGive() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 1),
        )

        assertNull(planner.order(step))
    }

    @Test
    fun copiesOfOneCloneCannotBeOrderedAgainstThemselves() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 4),
        )

        // Every order is the same order, so there is nothing to say — and the
        // tie is not winnable by ordering either way.
        assertNull(planner.order(step))
    }

    // -------------------------------------------------------------- the rule

    /**
     * Replay the decompiled loop over the order the planner gave, and check it
     * lands where the planner says it does.
     *
     * This is the test that would fail if the planner optimised for its own
     * idea of the rule rather than the game's.
     */
    @Test
    fun theOrderIsCheckedAgainstTheGamesOwnLoop() {
        val cases = listOf(
            Triple("GGGGGG", listOf("GGGGGG" to 2, "YYYYYY" to 2), Gene.SLOTS),
            Triple("YYYYYY", listOf("GGGGGG" to 2, "YYYYYY" to 2), Gene.SLOTS),
            Triple("GGGYYY", listOf("GGGYYY" to 2, "YYYGGG" to 2), Gene.SLOTS),
            Triple("GGGYYY", listOf("GGGGGG" to 2, "YYYYYY" to 2), Gene.SLOTS / 2),
            Triple("HHHHHH", listOf("HHHHHH" to 2, "GGGGGG" to 2, "YYYYYY" to 2), Gene.SLOTS),
        )

        cases.forEach { (aim, donors, expected) ->
            val step = step(
                aim = aim,
                outcome = List(Gene.SLOTS) { slot ->
                    donors.mapTo(mutableSetOf()) { (symbols, _) ->
                        genome(symbols).genes[slot]
                    }
                },
                donors = donors,
            )
            val order = assertNotNull(planner.order(step), "no order for $aim from $donors")

            val landed = (0 until Gene.SLOTS).count { slot ->
                dominantGene(order.plants.map { it.genes[slot] }) == genome(aim).genes[slot]
            }
            assertEquals(expected, order.decidedSlots, "planner count for $aim from $donors")
            assertEquals(expected, landed, "replayed count for $aim from $donors")
        }
    }

    @Test
    fun theSameStepAlwaysGivesTheSameOrder() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD, Gene.HARDINESS) },
            donors = listOf("GGGYYY" to 2, "YYYGGG" to 2, "HHHHHH" to 2),
        )

        val first = assertNotNull(planner.order(step))
        repeat(4) {
            assertEquals(
                first.plants.map { plant -> plant.symbols },
                assertNotNull(planner.order(step)).plants.map { plant -> plant.symbols },
            )
        }
    }

    // ------------------------------------------------------------- fixtures

    /**
     * `GrowableGenetics.GetDominantGeneWeighting`, transcribed.
     *
     * Deliberately a separate implementation from the planner's: a running
     * tally per gene type, a running best, and a strict `>` that leaves the
     * incumbent in place on a level score.
     */
    private fun dominantGene(genes: List<Gene>): Gene? {
        val weights = mutableMapOf<Gene, Int>()
        var dominantWeight = 0
        var dominant: Gene? = null
        genes.forEach { gene ->
            val total = weights.getOrElse(gene) { 0 } + GeneticsRules.Default.weightOf(gene)
            weights[gene] = total
            if (total > dominantWeight) {
                dominantWeight = total
                dominant = gene
            }
        }
        return dominant
    }

    private fun step(
        aim: String,
        outcome: List<Set<Gene>>,
        donors: List<Pair<String, Int>>,
    ) = BreedingStep(
        index = 0,
        donors = donors
            .map { (symbols, count) -> DonorPlacement(genome(symbols), count) }
            .toImmutableList(),
        outcome = PredictedGenome(outcome.map(::outcomeOf).toImmutableList()),
        result = genome(aim),
    )

    /** Candidates in [Gene.entries] order, which is what the solver produces. */
    private fun outcomeOf(candidates: Set<Gene>) =
        GeneOutcome(Gene.entries.filter { it in candidates }.toImmutableList())

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")
}
