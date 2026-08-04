package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneOutcome
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
 * transcription of it. And they pin the *aim*: an order is scored by replaying
 * all six slots into one genome and asking the [GeneTarget] whether it lands,
 * so a finishing round accepts any arrangement of the composition while a donor
 * round still wants the one named genome.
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

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 6)))

        assertTrue(order.landsOnPlan)
        assertTrue(order.isWorthShowing)
        assertEquals("GGGGGG", order.result.symbols)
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

        val forGrowth = assertNotNull(
            planner.order(step("GGGGGG", outcome, donors), GeneTarget(growth = 6))
        )
        val forYield = assertNotNull(
            planner.order(step("YYYYYY", outcome, donors), GeneTarget(yield = 6))
        )

        assertTrue(forGrowth.landsOnPlan)
        assertTrue(forYield.landsOnPlan)
        assertEquals("GGGGGG", forGrowth.plants.first().symbols)
        assertEquals("YYYYYY", forYield.plants.first().symbols)
        assertEquals("GGGGGG", forGrowth.result.symbols)
        assertEquals("YYYYYY", forYield.result.symbols)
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

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 3, yield = 3)))

        assertTrue(order.landsOnPlan)
        assertEquals("GGGYYY", order.plants.first().symbols)
        assertEquals("GGGYYY", order.result.symbols)
    }

    /**
     * The point of scoring the whole composition: an order that lands a
     * *different* arrangement of the same genes is advice, not a miss.
     *
     * `GYGYGY` and `YGYGYG` tie on every slot and can only ever come out as one
     * of themselves — neither is the named `GGGYYY` the round is reconstructed
     * around. The old planner scored slots against that one name and threw both
     * away for not matching it letter for letter. They are perfectly good 3G/3Y
     * clones, so the target accepts them and the order is shown.
     */
    @Test
    fun anEquallyValidArrangementOfTheCompositionIsShown() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GYGYGY" to 2, "YGYGYG" to 2),
        )

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 3, yield = 3)))

        assertTrue(order.landsOnPlan)
        assertTrue(order.isWorthShowing)
        assertNotEquals("GGGYYY", order.result.symbols)
        assertEquals("GYGYGY", order.result.symbols)
        // Different slot order, same composition — which is all the target asks.
        assertTrue(GeneTarget(growth = 3, yield = 3).isSatisfiedBy(order.result))
    }

    /**
     * Where no order can land the composition, the honest answer is `false`, not
     * a hopeful one. `GGGGGG` and `YYYYYY` carry the same gene in all six slots,
     * so whichever goes first takes every slot — the round is only ever `GGGGGG`
     * or `YYYYYY`, and 3G/3Y is out of reach whatever the order.
     */
    @Test
    fun anUnreachableCompositionIsReportedButNotShown() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 2, "YYYYYY" to 2),
        )

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 3, yield = 3)))

        // Carried for diagnostics, kept off the screen: a genome that misses is
        // a different certainty, not a better gamble.
        assertFalse(order.landsOnPlan)
        assertFalse(order.isWorthShowing)
        assertTrue(order.result.symbols == "GGGGGG" || order.result.symbols == "YYYYYY")
    }

    /**
     * A donor round still wants its one named genome, not merely the composition.
     *
     * When the round's result feeds the next one as a donor, slot order is what
     * gets crossed, so the aim is `bestCase` — a genome that does *not* satisfy
     * the target. Here `GGGYYY` is bred as a donor towards a `4G` target: the
     * order that reproduces it exactly lands, and one that only matches the gene
     * counts would not.
     */
    @Test
    fun aDonorRoundWantsTheNamedGenomeNotJustTheComposition() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGYYY" to 2, "YYYGGG" to 2),
        )

        // The aim does not satisfy the target, so the round is read the strict
        // way: land exactly `GGGYYY`, not any 3G/3Y arrangement.
        val order = assertNotNull(planner.order(step, GeneTarget(growth = 4)))

        assertTrue(order.landsOnPlan)
        assertEquals("GGGYYY", order.result.symbols)
        assertEquals("GGGYYY", order.plants.first().symbols)
    }

    // ------------------------------------------------- how much of it is advice

    /**
     * Only the plants that settle a tie are an instruction.
     *
     * Six donors, every slot tied three ways, and the whole round decided by
     * which pair completes first — so two plants carry the order and the other
     * four go in whenever. Numbering all six is what sends a player back to the
     * planter to fix an ordering that was never wrong.
     */
    @Test
    fun onlyThePlantsThatSettleATieAreCounted() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD, Gene.HARDINESS) },
            donors = listOf("GGGYYY" to 2, "YYYGGG" to 2, "HHHHHH" to 2),
        )

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 3, yield = 3)))

        assertEquals(6, order.plants.size)
        assertEquals(2, order.decisive)
    }

    /**
     * The claim [PlantingOrder.decisive] makes, checked rather than asserted:
     * hold the decisive prefix and shuffle everything after it however you like,
     * and the round still comes out at the same genome.
     *
     * Replayed through this file's own transcription of the game's loop, so a
     * planner that miscounted the prefix could not hide behind its own
     * arithmetic.
     */
    @Test
    fun theTailOfAnOrderCanBePlantedInAnyOrder() {
        val donors = listOf("GGGYYY" to 2, "YYYGGG" to 2, "HHHHHH" to 1, "GYHGYH" to 1)
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD, Gene.HARDINESS) },
            donors = donors,
        )

        val order = assertNotNull(planner.order(step, GeneTarget(growth = 3, yield = 3)))
        assertTrue(order.decisive < order.plants.size, "nothing left to shuffle")

        val head = order.plants.take(order.decisive)
        val tail = order.plants.drop(order.decisive)
        permutations(tail).forEach { shuffled ->
            val replayed = Genome(
                (0 until Gene.SLOTS).map { slot ->
                    assertNotNull(dominantGene((head + shuffled).map { it.genes[slot] }))
                }.toImmutableList()
            )
            assertEquals(
                order.result.symbols,
                replayed.symbols,
                "tail order ${shuffled.map { it.symbols }} changed the round",
            )
        }
    }

    // --------------------------------------------------- when there is not one

    /**
     * A slot no donor could take is one the middle plant keeps, and the step
     * does not say which gene that is. Replaying it would invent one out of the
     * donors that just lost it, so the whole round has nothing honest to say.
     */
    @Test
    fun aRoundWithAnUnresolvedSlotHasNoOrderToGive() {
        val step = BreedingStep(
            index = 0,
            donors = listOf(
                DonorPlacement(genome("GGGGGG"), 2),
                DonorPlacement(genome("YYYYYY"), 2),
            ).toImmutableList(),
            outcome = PredictedGenome(
                (List(Gene.SLOTS - 1) { outcomeOf(setOf(Gene.GROWTH, Gene.YIELD)) } +
                    GeneOutcome.Unchanged).toImmutableList()
            ),
            result = genome("GGGGGG"),
        )

        assertNull(planner.order(step, GeneTarget(growth = 6)))
    }

    @Test
    fun aRoundThatResolvesOutrightNeedsNoOrder() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH) },
            donors = listOf("GGGGGG" to 2, "YYYYYY" to 1),
        )

        assertNull(planner.order(step, GeneTarget(growth = 6)))
    }

    @Test
    fun aSingleDonorHasNoOrderToGive() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 1),
        )

        assertNull(planner.order(step, GeneTarget(growth = 6)))
    }

    @Test
    fun copiesOfOneCloneCannotBeOrderedAgainstThemselves() {
        val step = step(
            aim = "GGGGGG",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD) },
            donors = listOf("GGGGGG" to 4),
        )

        // Every order is the same order, so there is nothing to say.
        assertNull(planner.order(step, GeneTarget(growth = 6)))
    }

    // -------------------------------------------------------------- the rule

    /**
     * Replay the decompiled loop over the order the planner gave, and check the
     * genome it produces is the one the planner reports and lands where it says.
     *
     * This is the test that would fail if the planner optimised for its own idea
     * of the rule rather than the game's.
     */
    @Test
    fun theOrderIsCheckedAgainstTheGamesOwnLoop() {
        val cases = listOf(
            OrderCase("GGGGGG", listOf("GGGGGG" to 2, "YYYYYY" to 2), GeneTarget(growth = 6), true),
            OrderCase("YYYYYY", listOf("GGGGGG" to 2, "YYYYYY" to 2), GeneTarget(yield = 6), true),
            OrderCase(
                "GGGYYY",
                listOf("GGGYYY" to 2, "YYYGGG" to 2),
                GeneTarget(growth = 3, yield = 3),
                true,
            ),
            OrderCase(
                "GGGYYY",
                listOf("GGGGGG" to 2, "YYYYYY" to 2),
                GeneTarget(growth = 3, yield = 3),
                false,
            ),
            OrderCase(
                "HHHHHH",
                listOf("HHHHHH" to 2, "GGGGGG" to 2, "YYYYYY" to 2),
                GeneTarget(hardiness = 6),
                true,
            ),
        )

        cases.forEach { (aim, donors, target, expectedLands) ->
            val step = step(
                aim = aim,
                outcome = List(Gene.SLOTS) { slot ->
                    donors.mapTo(mutableSetOf()) { (symbols, _) ->
                        genome(symbols).genes[slot]
                    }
                },
                donors = donors,
            )
            val order = assertNotNull(planner.order(step, target), "no order for $aim from $donors")

            // Independently replay the game's loop over the order the planner
            // handed back; the genome it produces must be the reported result.
            val replayed = Genome(
                (0 until Gene.SLOTS).map { slot ->
                    assertNotNull(dominantGene(order.plants.map { it.genes[slot] }))
                }.toImmutableList()
            )
            assertEquals(order.result.symbols, replayed.symbols, "replay for $aim from $donors")
            assertEquals(expectedLands, order.landsOnPlan, "planner lands for $aim from $donors")
            assertEquals(
                expectedLands,
                target.isSatisfiedBy(replayed),
                "replayed lands for $aim from $donors",
            )
        }
    }

    @Test
    fun theSameStepAlwaysGivesTheSameOrder() {
        val step = step(
            aim = "GGGYYY",
            outcome = List(Gene.SLOTS) { setOf(Gene.GROWTH, Gene.YIELD, Gene.HARDINESS) },
            donors = listOf("GGGYYY" to 2, "YYYGGG" to 2, "HHHHHH" to 2),
        )
        val target = GeneTarget(growth = 3, yield = 3)

        val first = assertNotNull(planner.order(step, target))
        repeat(4) {
            assertEquals(
                first.plants.map { plant -> plant.symbols },
                assertNotNull(planner.order(step, target)).plants.map { plant -> plant.symbols },
            )
        }
    }

    // ------------------------------------------------------------- fixtures

    private data class OrderCase(
        val aim: String,
        val donors: List<Pair<String, Int>>,
        val target: GeneTarget,
        val expectedLands: Boolean,
    )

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

    /** Every arrangement of [items] — small lists only, which is all this needs. */
    private fun <T> permutations(items: List<T>): List<List<T>> {
        if (items.size <= 1) return listOf(items)
        return items.indices.flatMap { index ->
            val rest = items.toMutableList().apply { removeAt(index) }
            permutations(rest).map { listOf(items[index]) + it }
        }
    }
}
