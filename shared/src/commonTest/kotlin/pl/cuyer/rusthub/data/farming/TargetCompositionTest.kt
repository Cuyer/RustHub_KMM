package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneOutcome
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The target is a composition: `GGGYYY`, `GYGYGY` and `YYYGGG` are the same
 * plant, and a plan is finished by any of them.
 *
 * The planner used to cost the last round as though only one of them counted.
 * `bestCase()` picks G over Y over H whatever the player asked for, and
 * `successProbability` is the chance of rolling that one genome — so six
 * `[GYH]` slots read as `GGGGGG` at 1 in 729, when they finish a 3G/3Y plan 20
 * times in 729. Every ordering was being thrown away.
 *
 * Found by a player comparing a real pool against a web calculator: the app
 * quoted 1280 minutes for a pool it can finish in 729.
 *
 * The stricter reading is still right for a round that is *not* last, because
 * its result is a donor in the next one and slot 3 only ever fights slot 3.
 * [everyStepIsCostedByWhatItIsFor] pins that split.
 */
class TargetCompositionTest {

    private val solver = CrossbreedSolver()

    // ------------------------------------------------- counting every ordering

    @Test
    fun everyOrderingOfTheTargetCounts() {
        // Two of each, so every gene reaches 6 and clears even a red slot —
        // one of each only reaches 3, which takes nothing off anybody.
        val outcome = solver.crossbreed(
            listOf(
                genome("GYHGYH"), genome("GYHGYH"),
                genome("YHGYHG"), genome("YHGYHG"),
                genome("HGYHGY"), genome("HGYHGY"),
            ),
            genome("WWWWWW"),
        )
        assertEquals("[GYH][GYH][GYH][GYH][GYH][GYH]", outcome.display)

        val match = assertNotNull(outcome.matching(GeneTarget.Temperate))

        // 20 = the ways to deal three Gs among six slots, out of 3^6 rolls.
        assertEquals(20.0 / 729.0, match.probability, absoluteTolerance = TOLERANCE)
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(match.genome))
    }

    /** The old reading of the same outcome, kept as the contrast. */
    @Test
    fun theFixedGeneOrderWouldHaveMissedItEntirely() {
        // Two of each, so every gene reaches 6 and clears even a red slot —
        // one of each only reaches 3, which takes nothing off anybody.
        val outcome = solver.crossbreed(
            listOf(
                genome("GYHGYH"), genome("GYHGYH"),
                genome("YHGYHG"), genome("YHGYHG"),
                genome("HGYHGY"), genome("HGYHGY"),
            ),
            genome("WWWWWW"),
        )

        val bestCase = assertNotNull(outcome.bestCase())

        assertEquals("GGGGGG", bestCase.symbols)
        assertFalse(GeneTarget.Temperate.isSatisfiedBy(bestCase))
        assertEquals(1.0 / 729.0, outcome.successProbability, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun slotOrderDoesNotDecideWhetherATargetIsMet() {
        listOf("GGGYYY", "YYYGGG", "GYGYGY", "YGYGYG").forEach { raw ->
            assertTrue(
                GeneTarget.Temperate.isSatisfiedBy(genome(raw)),
                "$raw is three growth and three yield",
            )
        }
    }

    @Test
    fun anOutcomeThatCannotRollTheTargetHasNoMatch() {
        // Hardiness everywhere: no arrangement of it is 3G/3Y.
        assertNull(
            solver.crossbreed(listOf(genome("HHHHHH"), genome("HHHHHH")), genome("WWWWWW"))
                .matching(GeneTarget.Temperate),
        )
        // A red anywhere disqualifies the whole genome.
        assertNull(
            solver.crossbreed(listOf(genome("GGGYYW"), genome("GGGYYW")), genome("XXXXXX"))
                .matching(GeneTarget.Temperate),
        )
        // No donors at all: the plant keeps what it had, which is off target.
        assertNull(solver.crossbreed(emptyList(), genome("WWWWWW")).matching(GeneTarget.Temperate))
    }

    /**
     * A partial target cannot be met exactly, so it has no match. Six beneficial
     * slots always sum to six, while `GeneTarget.isSatisfiedBy` wants the counts
     * to be equal — worth pinning, because the class KDoc reads as though "at
     * least two hardiness" were supported. Every shipped preset totals six.
     */
    @Test
    fun aTargetThatDoesNotTotalSixHasNoMatch() {
        val partial = GeneTarget(hardiness = 2)
        assertEquals(2, partial.total)

        assertNull(
            solver.crossbreed(listOf(genome("HHHHHH"), genome("HHHHHH")), genome("WWWWWW"))
                .matching(partial),
        )
        GeneTarget.presets.forEach { preset ->
            assertEquals(Gene.SLOTS, preset.total, "${preset.symbols} totals ${preset.total}")
        }
    }

    /**
     * The counting is a table walk, not an enumeration, so check it against an
     * enumeration: 4096 outcomes built from four candidate sets across six
     * slots, each one's every roll counted by hand.
     */
    @Test
    fun matchingAgreesWithCountingEveryRoll() {
        val sets = listOf(
            listOf(Gene.GROWTH),
            listOf(Gene.GROWTH, Gene.YIELD),
            listOf(Gene.GROWTH, Gene.YIELD, Gene.HARDINESS),
            listOf(Gene.GROWTH, Gene.WATER),
        ).map { GeneOutcome(it.toImmutableList()) }

        var checked = 0

        fun walk(slot: Int, built: List<GeneOutcome>) {
            if (slot == Gene.SLOTS) {
                checked++
                val outcome = PredictedGenome(built.toImmutableList())
                val expected = countEveryRoll(outcome, GeneTarget.Temperate)
                val match = outcome.matching(GeneTarget.Temperate)

                if (expected == 0.0) {
                    assertNull(match, "${outcome.display} cannot roll the target")
                } else {
                    val found = assertNotNull(match, "${outcome.display} can roll the target")
                    assertEquals(
                        expected,
                        found.probability,
                        absoluteTolerance = TOLERANCE,
                        message = outcome.display,
                    )
                    // The genome it names has to be one of the rolls it counted.
                    assertTrue(GeneTarget.Temperate.isSatisfiedBy(found.genome))
                    found.genome.genes.forEachIndexed { index, gene ->
                        assertTrue(
                            gene in outcome.slots[index].candidates,
                            "${found.genome.symbols} is not a roll of ${outcome.display}",
                        )
                    }
                }
                return
            }
            sets.forEach { walk(slot + 1, built + it) }
        }

        walk(0, emptyList())
        assertEquals(4096, checked)
    }

    // ------------------------------------------------------- what the planner does

    /**
     * The pool a player pasted in, and the plan that came back.
     *
     * The app first said 1280 minutes: it counted only the one ordering
     * `bestCase` named. Counting every ordering takes the same pool to 729.
     * Pricing the misses — a planting that plants a clone you keep — takes it to
     * about 145. All three are the same rules and the same planter.
     *
     * The bounds rather than a number, because the valuation is deliberately
     * capped (top arrangements, capped misses, node budget) and every cap moves
     * the answer back towards the replant figure. What must hold is that it sits
     * between the true optimum and the number it replaces.
     */
    /**
     * The pasted pool holds one `YYYYYY` and nothing else carrying `Y` in the
     * back half, so `Y` tops out at 3 there and can never take a slot off
     * anything. A second copy is what makes the target reachable at all — which
     * is the defended bar's blunt lesson: clone before you breed.
     */
    @Test
    fun oneCopyOfAGeneCanNeverTakeASlot() = runBlocking {
        val single = assertNotNull(solver.solve(pastedPool(), GeneTarget.Temperate))
        assertFalse(single.reachesTarget)

        val cloned = pastedPool().map { entry ->
            if (entry.genome.symbols == "YYYYYY") entry.copy(quantity = 2) else entry
        }
        assertTrue(assertNotNull(solver.solve(cloned, GeneTarget.Temperate)).reachesTarget)
    }

    @Test
    fun theSolverPricesWhatTheMissesAreWorth() = runBlocking {
        val pool = pastedPool().map { entry ->
            if (entry.genome.symbols == "YYYYYY") entry.copy(quantity = 2) else entry
        }
        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        assertTrue(plan.reachesTarget)
        assertTrue(plan.expectedRounds > 0.0 && plan.expectedRounds.isFinite())
        // Pricing the misses can only ever lower the cost of replanting one
        // arrangement forever, never raise it.
        assertTrue(
            plan.expectedRounds <= plan.steps.sumOf { it.expectedAttempts } + TOLERANCE,
            "priced above the replant cost: ${plan.expectedRounds}",
        )

        val step = plan.steps.first()
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(assertNotNull(step.result)))
        // The per-planting odds stay the odds of *that* planting finishing —
        // the total is what accounts for the misses, not this.
        assertEquals(
            assertNotNull(step.outcome.matching(GeneTarget.Temperate)).probability,
            step.successProbability,
            absoluteTolerance = TOLERANCE,
        )
    }

    /**
     * The split that keeps this sound. A round that finishes the plan is costed
     * by the odds of landing on the target at all; a round that only feeds the
     * next one keeps the odds of its one named genome, because that ordering is
     * what the next round breeds from.
     */
    @Test
    fun everyStepIsCostedByWhatItIsFor() = runBlocking {
        GeneTarget.presets.forEach { target ->
            val plan = assertNotNull(solver.solve(pastedPool(), target))

            plan.steps.forEach { step ->
                val result = assertNotNull(step.result)
                val expected = if (target.isSatisfiedBy(result)) {
                    assertNotNull(step.outcome.matching(target)).probability
                } else {
                    step.outcome.successProbability
                }
                assertEquals(
                    expected,
                    step.successProbability,
                    absoluteTolerance = TOLERANCE,
                    message = "${target.symbols} step ${step.index + 1} (${result.symbols})",
                )
            }
        }
    }

    /** A step built without an opinion still costs what it always did. */
    @Test
    fun theDefaultCostIsTheStricterReading() {
        val outcome = solver.crossbreed(
            listOf(genome("GGGGGG"), genome("GGGGGG"), genome("YYYYYY"), genome("YYYYYY")),
            genome("WWWWWW"),
        )
        val step = BreedingStep(
            index = 0,
            donors = emptyList<DonorPlacement>().toImmutableList(),
            outcome = outcome,
            result = outcome.bestCase(),
        )

        assertEquals(
            outcome.successProbability,
            step.successProbability,
            absoluteTolerance = TOLERANCE,
        )
    }

    // -------------------------------------------------------------- fixtures

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")

    private fun clone(raw: String, quantity: Int = 1): CloneEntry =
        CloneEntry(id = raw, genome = genome(raw), quantity = quantity)

    /** `GGGHHH;GGGHHH;YYYYYY;WWWWWW;XXXXXX;GYHWXG;WWWWWW;HHHGGG`, as pasted. */
    private fun pastedPool(): List<CloneEntry> = listOf(
        clone("GGGHHH", quantity = 2),
        clone("YYYYYY"),
        clone("WWWWWW", quantity = 2),
        clone("XXXXXX"),
        clone("GYHWXG"),
        clone("HHHGGG"),
    )

    /** Every roll of [outcome], counted one at a time. */
    private fun countEveryRoll(outcome: PredictedGenome, target: GeneTarget): Double {
        var rolls = 0L
        var hits = 0L

        fun walk(slot: Int, growth: Int, yield: Int, hardiness: Int, clean: Boolean) {
            if (slot == Gene.SLOTS) {
                rolls++
                if (clean &&
                    growth == target.growth &&
                    yield == target.yield &&
                    hardiness == target.hardiness
                ) {
                    hits++
                }
                return
            }
            outcome.slots[slot].candidates.forEach { gene ->
                when (gene) {
                    Gene.GROWTH -> walk(slot + 1, growth + 1, yield, hardiness, clean)
                    Gene.YIELD -> walk(slot + 1, growth, yield + 1, hardiness, clean)
                    Gene.HARDINESS -> walk(slot + 1, growth, yield, hardiness + 1, clean)
                    Gene.WATER, Gene.EMPTY -> walk(slot + 1, growth, yield, hardiness, false)
                }
            }
        }

        walk(0, 0, 0, 0, true)
        return if (rolls == 0L) 0.0 else hits.toDouble() / rolls.toDouble()
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
