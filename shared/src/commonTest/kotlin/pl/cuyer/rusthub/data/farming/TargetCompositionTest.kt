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
     * A target that does not total six means **at least** that many.
     *
     * The class KDoc always said so — *"a target of 2H that sums to 2 means at
     * least two hardiness, fill the rest with anything beneficial"* — but
     * `isSatisfiedBy` demanded equality and `matching` counted down to an exact
     * landing, so a partial target was unsatisfiable by construction: six
     * beneficial slots cannot hold two `H` and nothing else. The screen's
     * steppers let one be dialled in the whole time, and the plan then reported
     * a target it could never reach however good the library was.
     */
    @Test
    fun aPartialTargetMeansAtLeastThatMany() {
        val partial = GeneTarget(hardiness = 2)
        assertEquals(2, partial.total)

        assertTrue(partial.isSatisfiedBy(genome("GGGGHH")))
        assertTrue(partial.isSatisfiedBy(genome("HHHHHH")))
        assertTrue(partial.isSatisfiedBy(genome("GYHYGH")))
        assertFalse(partial.isSatisfiedBy(genome("GGGGGH")), "one H is not two")
        assertFalse(partial.isSatisfiedBy(genome("GGGGHW")), "a W is never on target")

        // Six [GYH] slots: 473 of the 729 rolls carry two or more H.
        val outcome = solver.crossbreed(
            listOf(
                genome("GGGGGG"), genome("GGGGGG"),
                genome("YYYYYY"), genome("YYYYYY"),
                genome("HHHHHH"), genome("HHHHHH"),
            ),
            genome("WWWWWW"),
        )
        assertEquals("[GYH][GYH][GYH][GYH][GYH][GYH]", outcome.display)

        val match = assertNotNull(outcome.matching(partial))
        assertTrue(partial.isSatisfiedBy(match.genome))
        assertEquals(473.0 / 729.0, match.probability, absoluteTolerance = TOLERANCE)

        GeneTarget.presets.forEach { preset ->
            assertEquals(Gene.SLOTS, preset.total, "${preset.symbols} totals ${preset.total}")
        }
    }

    /**
     * A target totalling six is still exact, which "at least" gives for free.
     *
     * Six beneficial slots sum to six and so do the counts, so a genome one gene
     * over on growth is one gene under somewhere else — there is no genome that
     * clears every count without matching them all.
     */
    @Test
    fun aFullTargetIsStillExact() {
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(genome("GGGYYY")))
        assertFalse(GeneTarget.Temperate.isSatisfiedBy(genome("GGGGYY")), "four G is not three")
        assertFalse(GeneTarget.Temperate.isSatisfiedBy(genome("GGYYHH")), "an H is not asked for")
        assertTrue(GeneTarget.MaxGrowth.isSatisfiedBy(genome("GGGGGG")))
        assertFalse(GeneTarget.MaxGrowth.isSatisfiedBy(genome("GGGGGY")))
    }

    /**
     * What the banner needs to say why a plan missed.
     *
     * Two gene strings side by side do not show it: the result comes out in slot
     * order, so `YYGYGG` under a target of `GGGGYY` reads as a shuffle when the
     * difference is one `G`. Sorting the result makes the counts line up, and
     * the shortfall names the gene outright.
     */
    @Test
    fun aMissedTargetCanSayWhichGeneIsShort() {
        val target = GeneTarget(growth = 4, yield = 2)
        val achieved = genome("YYGYGG")

        assertEquals("GGGGYY", target.symbols)
        assertEquals("GGGYYY", achieved.sortedSymbols)
        assertFalse(target.isSatisfiedBy(achieved))
        assertEquals(listOf(Gene.GROWTH to 1), target.shortfallFrom(achieved))

        // Nothing to report once the target is met.
        assertTrue(target.shortfallFrom(genome("GYGGYG")).isEmpty())
        assertTrue(target.isSatisfiedBy(genome("GYGGYG")))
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
     * A gene the donors can never win is not a gene the plan cannot have.
     *
     * This pool holds one `YYYYYY` and nothing else carrying `Y` in the back
     * half, so `Y` tops out at 3 there and can never take a slot off anything.
     * The target is still reachable, because a slot does not have to be *won* —
     * it can be **kept**, by putting a plant that already has it in the middle.
     * That is the whole difference the defended bar makes.
     *
     * Stated on the rule rather than on `step.centre`, which used to be asserted
     * non-null here. That was never the claim: the solver is free to reach the
     * same target with donors that overwhelm every slot, and then there is no
     * middle plant to name — a better plan, and one that would have failed an
     * assertion about how the answer was arrived at rather than what it is.
     *
     * The pool is one where no donor carries `Y` at all, which is what makes the
     * claim checkable rather than merely likely. It used to lean on [pastedPool],
     * where `Y` came from a single `YYYYYY` — and once rounds were costed over
     * walk orders rather than slot by slot, that pool turned out not to reach a
     * 3G/3Y target by any route: the same two copies that win the front half
     * carry their own genes into the back half, so no ordering splits them.
     */
    @Test
    fun aGeneTheDonorsCannotWinCanStillBeKept() = runBlocking {
        // Y tops out at 3 in the back half, which takes nothing off a green
        // slot — and the middle plant keeps it there anyway.
        assertEquals(
            "GGGYYY",
            solver.crossbreed(
                listOf(genome("GGGGGG"), genome("GGGYYY")),
                genome("YYYYYY"),
            ).display,
        )

        val plan = assertNotNull(solver.solve(keptGenePool(), GeneTarget.Temperate))

        assertTrue(plan.reachesTarget)
        assertEquals("GGGYYY", plan.finalGenome?.symbols)
        // The whole point: every `Y` in the answer was kept, never won. Two
        // donors disagreeing at three each leaves the middle plant's own gene
        // standing, because the bar is something to exceed rather than reach.
        plan.steps.forEach { step ->
            step.donors.forEach { placement ->
                assertFalse(
                    placement.genome.genes.any { it == Gene.YIELD },
                    "a donor carried Y: ${placement.genome.symbols}",
                )
            }
        }
    }

    @Test
    fun theSolverPricesWhatTheMissesAreWorth() = runBlocking {
        val plan = assertNotNull(solver.solve(pastedPool(), GeneTarget.Temperate))

        assertTrue(plan.expectedRounds > 0.0 && plan.expectedRounds.isFinite())
        // Pricing the misses can only ever lower the cost of replanting one
        // arrangement forever, never raise it.
        assertTrue(
            plan.expectedRounds <= plan.steps.sumOf { it.expectedAttempts } + TOLERANCE,
            "priced above the replant cost: ${plan.expectedRounds}",
        )

        // The last round is the one the plan ends on; earlier ones breed the
        // intermediates it needs. The per-planting odds stay the odds of *that*
        // planting landing what it is planted for — the total is what accounts
        // for the misses, not this.
        val step = plan.steps.last()
        assertEquals(plan.finalGenome?.symbols, step.result?.symbols)
        assertTrue(step.successProbability > 0.0 && step.successProbability <= 1.0)
    }

    /**
     * The split that keeps this sound. A round that finishes the plan is costed
     * by the odds of landing on the target at all; a round that only feeds the
     * next one keeps the odds of its one named genome, because that ordering is
     * what the next round breeds from.
     */
    @Test
    fun everyStepIsCostedByWhatItIsFor() = runBlocking {
        val walkOrders = WalkOrderOutcomes()

        GeneTarget.presets.forEach { target ->
            val plan = assertNotNull(solver.solve(pastedPool(), target))

            plan.steps.forEach { step ->
                val result = assertNotNull(step.result)
                // Both readings come off the walk-order distribution, not off
                // the slots multiplied together: the six are settled by one
                // ordering, so the product is a number for a round nobody is
                // planting. Where there is no distribution to read the step
                // falls back to the slots, and so does this.
                val outcomes = walkOrders.of(step.donors, step.outcome)
                val expected = if (outcomes != null) {
                    if (target.isSatisfiedBy(result)) {
                        outcomes.chanceOf { target.isSatisfiedBy(it) }
                    } else {
                        assertNotNull(outcomes.chances[result])
                    }
                } else if (target.isSatisfiedBy(result)) {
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

    /**
     * A step is never costed for a genome the round cannot roll.
     *
     * The bug that made this necessary: six slots read one at a time look
     * independent, so `2×GGGHHH` beside `2×HHHYYY` reads as `[GH][GH][GH][YH][YH][YH]`
     * and `GGGYYY` looks like a 1-in-64 shot. One walk settles all six, so the
     * round is `GGGHHH` or `HHHYYY` and nothing in between — and the planner was
     * quoting hours against a genome no planting of those donors can produce.
     */
    @Test
    fun aStepIsOnlyEverCostedForSomethingItCanProduce() = runBlocking {
        val walkOrders = WalkOrderOutcomes()

        GeneTarget.presets.forEach { target ->
            val plan = assertNotNull(solver.solve(pastedPool(), target))

            plan.steps.forEach { step ->
                val outcomes = walkOrders.of(step.donors, step.outcome) ?: return@forEach
                val result = assertNotNull(step.result)
                assertTrue(
                    outcomes.chances.containsKey(result),
                    "${target.symbols} step ${step.index + 1} aims at ${result.symbols}, " +
                        "which no ordering of its donors produces",
                )
                assertTrue(
                    step.successProbability > 0.0,
                    "${target.symbols} step ${step.index + 1} costed at zero",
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
    /**
     * A pool where `Y` can only ever be kept, never won.
     *
     * No donor carries a `Y` anywhere. `GGGHHH` and `GGGGGG` agree on the front
     * half — six between them, so `G` takes it — and disagree on the back, three
     * each, which clears no bar at all. So a `YYYYYY` in the middle keeps its
     * back half and the round lands `GGGYYY` outright.
     */
    private fun keptGenePool(): List<CloneEntry> = listOf(
        clone("GGGHHH"),
        clone("GGGGGG"),
        clone("YYYYYY"),
    )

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
