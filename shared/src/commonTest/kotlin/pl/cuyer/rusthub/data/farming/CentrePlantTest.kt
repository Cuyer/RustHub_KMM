package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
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
 * Does the plant in the middle of the planter keep any of its own genes?
 *
 * The planner says no: [BreedingStep] has no centre, `PlanterGrid` labels the
 * middle cell "any plant", and `docs/farming-calculator.md` §2.3 carries a
 * retraction saying the centre was never a decision. This file is the evidence
 * for that answer, and — more usefully — the evidence for what it rests on.
 *
 * ### What is actually true
 *
 * 1. **The receiving plant contributes nothing to the tally.** Structural: the
 *    solver's `crossbreed` takes donors and nothing else, matching the reference
 *    implementation (`wgn.si/genetics/genetics-worker.js`, `crossbreed(parents)`)
 *    and the community rule that a plant reads its neighbours "not including
 *    itself".
 * 2. **No slot can go unresolved, so the middle keeps nothing.** *Not*
 *    structural. It holds only because `greenWeight == threshold`, so the
 *    lightest possible donor still reaches the bar on its own. §1 below proves
 *    it exhaustively for the shipped numbers rather than by sampling.
 * 3. **Move the threshold above the green weight and (2) collapses.** §3 shows
 *    the middle plant turning a 1-in-32 gamble into a certainty in the same
 *    round — exactly the "only some slots need swapping" case — and shows what
 *    the solver does with it today, which is drop it on the floor.
 *
 * That matters because [GeneticsRules] is a constructor-injected `data class`
 * (`single { GeneticsRules.Default }`) whose `init` constrains the weights and
 * the donor cap but *not* the threshold, and whose whole reason for existing is
 * §2.4 of the design note: retune it from RemoteConfig when the game patches,
 * without an app release. The retraction is correct for today's constants and
 * silently wrong for a plausible push.
 *
 * §1 generalises `CrossbreedSolverTest.oneDonorResolvesEverySlot`, which samples
 * 25 single-donor genomes; the sweep here is every arrangement a large planter
 * can hold.
 */
class CentrePlantTest {

    private val solver = CrossbreedSolver()

    // ------------------------- 1. the middle keeps nothing, for these numbers

    /**
     * Exhaustive: no arrangement of 1..8 donors leaves a slot for the middle
     * plant to fill.
     *
     * Slots resolve independently (pinned by [slotsResolveIndependentlyOfEachOther]),
     * so a slot's outcome is a function of one thing only — the multiset of
     * genes the donors put in *that* slot. Enumerating every such multiset of
     * size 1..[GeneticsRules.DEFAULT_MAX_DONORS] therefore covers every planter
     * a player can physically lay out, not a sample of them.
     */
    @Test
    fun everyDonorArrangementInALargePlanterResolvesEverySlot() {
        var arrangements = 0

        forEachSlotMultiset { donors ->
            arrangements++
            val outcome = solver.crossbreed(donors)

            assertFalse(
                outcome.hasUnchangedSlots,
                "${donors.joinToString(" ") { it.symbols }} left a slot unresolved",
            )
            assertNotNull(outcome.bestCase())
        }

        assertEquals(SLOT_MULTISETS, arrangements)
    }

    /**
     * The reduction the sweep above depends on: slot 3 only ever competes
     * against slot 3. Rotate every donor's genes one slot to the right and the
     * whole outcome rotates with them.
     */
    @Test
    fun slotsResolveIndependentlyOfEachOther() {
        val donors = listOf(genome("GWXYHG"), genome("YYHGWX"), genome("XGWHYG"))

        val straight = solver.crossbreed(donors)
        val rotated = solver.crossbreed(donors.map(::rotateRight))

        repeat(Gene.SLOTS) { slot ->
            assertEquals(
                straight.slots[(slot + Gene.SLOTS - 1) % Gene.SLOTS].candidates,
                rotated.slots[slot].candidates,
                "slot $slot did not follow its genes",
            )
        }
    }

    /**
     * The load-bearing coincidence, named. A green donor lands *exactly* on the
     * threshold, which is the only reason one donor is always enough. Nothing
     * enforces this: [GeneticsRules] validates the weights and the donor cap and
     * says nothing about the threshold.
     */
    @Test
    fun aLoneGreenDonorLandsExactlyOnTheThreshold() {
        val rules = GeneticsRules.Default

        Gene.beneficial.forEach { green ->
            assertEquals(rules.threshold, rules.weightOf(green), "${green.symbol} weight")
        }
        assertTrue(rules.weightOf(Gene.WATER) > rules.threshold)
        assertEquals("GGGGGG", solver.crossbreed(listOf(genome("GGGGGG"))).display)
    }

    /**
     * The player's version of the question: a plant that is already right in
     * five of six slots gets no protection for those five.
     */
    @Test
    fun theMiddleKeepsNothingEvenWhereItsGeneWasAlreadyRight() {
        val middle = genome("GGGYYW")
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(genome("GGGYYY")))
        assertFalse(GeneTarget.Temperate.isSatisfiedBy(middle))

        // One donor takes all six slots, not just the one that needed fixing.
        val outcome = solver.crossbreed(listOf(genome("WWWWWW")))

        assertEquals("WWWWWW", outcome.display)
        repeat(Gene.SLOTS - 1) { slot ->
            assertEquals(
                listOf(Gene.WATER),
                outcome.slots[slot].candidates,
                "slot $slot kept the middle plant's ${middle.genes[slot].symbol}",
            )
        }
    }

    /**
     * Stated as a difference rather than an absence: a model that *does* let the
     * middle plant keep its gene wherever the donors fall short predicts exactly
     * what the shipped one predicts, for every planter and every centre.
     *
     * That is the honest form of "the centre is not a decision" — not "the code
     * has no centre parameter", but "adding one would change no answer".
     */
    @Test
    fun aCentreAwareModelChangesNothingUnderTheShippedRules() {
        val centres = listOf("GGGYYY", "WWWWWW", "GYHWXG", "XXXXXX").map(::genome)
        var compared = 0

        forEachSlotMultiset { donors ->
            val donorsOnly = solver.crossbreed(donors)
            centres.forEach { centre ->
                compared++
                assertEquals(donorsOnly, withCentre(centre, donorsOnly))
            }
        }

        assertEquals(SLOT_MULTISETS * centres.size, compared)
    }

    /** End to end: every slot of every step a real solve emits comes from donors. */
    @Test
    fun everySlotOfEveryStepIsDictatedByThatStepsDonors() = runBlocking {
        // The library's best clone is already right in five of six slots.
        val pool = listOf(
            clone("GGGHHH"),
            clone("GGGGGG", quantity = 3),
            clone("HHHYYY"),
            clone("YYYYYY", quantity = 3),
            clone("GGGYYW"),
        )

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))
        assertTrue(plan.steps.isNotEmpty())

        plan.steps.forEach { step ->
            val donors = step.donors.flatMap { placement ->
                List(placement.count) { placement.genome }
            }
            assertEquals(solver.crossbreed(donors).display, step.outcome.display)
            assertFalse(step.outcome.hasUnchangedSlots)
        }
    }

    // ------------------------------- 2. a tie is a roll, not a retained gene

    /**
     * The other way the middle plant could have mattered, and the assumption
     * this app inherited from the reference implementation: tied genes are a
     * uniform roll between them, so the slot still changes.
     *
     * Some community write-ups describe a tie as "no crossbreed happens at that
     * slot" instead, which would hand the slot back to the plant in the middle
     * and make choosing it a real decision on today's numbers. The sources
     * conflict and this is the assumption in force — if it is ever settled the
     * other way, this test is the one that has to change, and §3 becomes the
     * everyday case rather than the hypothetical one.
     */
    @Test
    fun aTieIsARollBetweenTheTiedGenesNotAKeptGene() {
        val outcome = solver.crossbreed(listOf(genome("GGGGGG"), genome("YYYYYY")))

        assertEquals("[GY][GY][GY][GY][GY][GY]", outcome.display)
        assertFalse(outcome.hasUnchangedSlots)
        assertEquals(1.0 / 64.0, outcome.successProbability, absoluteTolerance = TOLERANCE)
    }

    // ----------------------- 3. move the threshold and the middle plant matters

    /** With the bar above a green donor's weight, a lone green stops clearing it. */
    @Test
    fun aThresholdAboveTheGreenWeightLeavesSlotsUnresolved() {
        val strict = CrossbreedSolver(THRESHOLD_ABOVE_GREEN)

        assertEquals("??????", strict.crossbreed(listOf(genome("GGGGGG"))).display)
        assertEquals(
            "GGGGGG",
            strict.crossbreed(listOf(genome("GGGGGG"), genome("GGGGGG"))).display,
        )
        // Reds still outweigh it, so this is not "nothing resolves".
        assertEquals("WWWWWW", strict.crossbreed(listOf(genome("WWWWWW"))).display)
    }

    /**
     * The case the whole question is about, made concrete.
     *
     * `GGGYYW` is one slot from the Temperate target. Two donors carry `Y` in
     * that slot and disagree everywhere else, so the only slot they can agree on
     * is the one that needed changing.
     *
     * Under the shipped rules the disagreement is a tie rather than a shortfall,
     * so the donors take all six slots and five coin flips the middle plant had
     * already won get re-flipped: a 1-in-32 round. Under a threshold above the
     * green weight the same two plants change the one slot and leave the rest,
     * and the round is a certainty. Same donors, same planter — a 32× difference
     * in expected time, and it is entirely down to whether the middle plant
     * keeps what it already had.
     */
    @Test
    fun andThereTheMiddlePlantTurnsAGambleIntoACertainty() {
        val middle = genome("GGGYYW")
        val donors = listOf(genome("GGGGGY"), genome("HHHHHY"))

        val shipped = solver.crossbreed(donors)
        assertEquals("[GH][GH][GH][GH][GH]Y", shipped.display)
        assertEquals(1.0 / 32.0, shipped.successProbability, absoluteTolerance = TOLERANCE)
        assertFalse(GeneTarget.Temperate.isSatisfiedBy(assertNotNull(shipped.bestCase())))

        val unresolved = CrossbreedSolver(THRESHOLD_ABOVE_GREEN).crossbreed(donors)
        assertEquals("?????Y", unresolved.display)

        val kept = withCentre(middle, unresolved)
        val result = assertNotNull(kept.bestCase())
        assertEquals("GGGYYY", result.symbols)
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(result))
        assertEquals(1.0, kept.successProbability, absoluteTolerance = TOLERANCE)
    }

    /**
     * And what the planner does with that round today: nothing. A `?` makes
     * `bestCase()` null, which makes `BreedingStep.result` null, which makes
     * `solve` skip the result outright.
     *
     * Pinning current behaviour, not endorsing it. The scoring makes it worse
     * than it looks: an unresolved slot scores `VALUE_UNCHANGED = 0.0`, better
     * than a red's `-5.0`, so these arrangements *outrank* buildable ones in the
     * beam and are then discarded at the last moment.
     */
    @Test
    fun butNoStepCanCarryAnUnresolvedSlot() {
        val outcome = CrossbreedSolver(THRESHOLD_ABOVE_GREEN)
            .crossbreed(listOf(genome("GGGGGY"), genome("HHHHHY")))

        assertTrue(outcome.hasUnchangedSlots)
        assertNull(outcome.bestCase())
    }

    /**
     * The end of that chain, as the player would meet it: a library the shipped
     * solver plans a one-round path from comes back with no plan at all.
     *
     * `GGGHHH` + `HHHYYY` reaches `GGGYYY` today (`CrossbreedSolverTest`
     * .anAmbiguousStepCostsMoreThanOneRound pins that). Raise the threshold and
     * every arrangement of those two leaves `?`s, every candidate step is
     * dropped, the beam empties, and the fallback reports the best genome the
     * player already owns — with no diagnostic saying a rule change did it.
     */
    @Test
    fun soTheSolverAnswersASolvablePoolWithNoPlanAtAll() = runBlocking {
        val pool = listOf(clone("GGGHHH"), clone("HHHYYY"))

        val shipped = assertNotNull(solver.solve(pool, GeneTarget.Temperate))
        assertTrue(shipped.reachesTarget)
        assertEquals("GGGYYY", shipped.finalGenome?.symbols)
        assertEquals(1, shipped.generations)

        val strict = assertNotNull(
            CrossbreedSolver(THRESHOLD_ABOVE_GREEN).solve(pool, GeneTarget.Temperate)
        )

        assertTrue(strict.steps.isEmpty())
        assertFalse(strict.reachesTarget)
        assertEquals(0.0, strict.expectedRounds, absoluteTolerance = TOLERANCE)
    }

    // ------------------------- 4. the middle plant the donors have to live next to

    /**
     * The middle plant is not inert even today — it is a donor to everything
     * around it.
     *
     * In the four-corner layout the plan is costed on, each corner's only
     * planted neighbour is the middle (the four edge cells are empty). One donor
     * resolves every slot, so each corner comes out of the round as a copy of
     * the middle plant's genome. Whether the game resolves all nine plants at
     * once or one after another does not change that: the corner ends up as the
     * middle, before or after the middle itself changes.
     */
    @Test
    fun aDonorWhoseOnlyPlantedNeighbourIsTheMiddleComesBackAsTheMiddle() {
        val letters = listOf("G", "Y", "H", "W", "X")

        letters.forEach { first ->
            letters.forEach { second ->
                val middle = genome(first.repeat(3) + second.repeat(3))

                val corner = solver.crossbreed(listOf(middle))

                assertTrue(corner.isDeterministic, "$middle left a corner ambiguous")
                assertEquals(middle.symbols, assertNotNull(corner.bestCase()).symbols)
            }
        }
    }

    /**
     * Yet a four-donor step reports nothing lost.
     *
     * [BreedingStep.crowdedDonors] counts donors past the four that fit without
     * touching *each other*, and its KDoc — like `PlanterGrid`'s and §2.3 of the
     * design note — reads that as "these four survive the round and are
     * available for the next one". By the rule the test above applies they do
     * not: all four come back as the middle plant.
     *
     * Pinning current behaviour. The consequence is that a plan reusing a donor
     * genome in a later generation is costed as free when it is not, and that
     * choosing the middle plant *is* a decision today — it decides what the four
     * donors turn into — just not the decision the retraction was about.
     */
    @Test
    fun yetAFourDonorStepIsCostedAsIfEveryDonorSurvived() {
        val donors = listOf("GGGHHH", "GGGGGG", "HHHYYY", "YYYYYY").map(::genome)
        val outcome = solver.crossbreed(donors)
        val step = BreedingStep(
            index = 0,
            donors = donors.map { DonorPlacement(it, count = 1) }.toImmutableList(),
            outcome = outcome,
            result = outcome.bestCase(),
        )

        assertEquals("GGGYYY", assertNotNull(step.result).symbols)
        assertEquals(GeneticsRules.NON_ADJACENT_DONORS, step.donorCount)
        assertEquals(0, step.crowdedDonors)

        // What those four actually become, for any middle the player picks.
        val middle = genome("WXWXWX")
        val cornerAfter = assertNotNull(solver.crossbreed(listOf(middle)).bestCase())

        assertEquals(middle.symbols, cornerAfter.symbols)
        donors.forEach { donor ->
            assertNotEquals(
                donor.symbols,
                cornerAfter.symbols,
                "${donor.symbols} was costed as surviving",
            )
        }
    }

    // -------------------------------------------------------------- fixtures

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")

    private fun clone(raw: String, quantity: Int = 1): CloneEntry =
        CloneEntry(id = raw, genome = genome(raw), quantity = quantity)

    private fun rotateRight(genome: Genome): Genome =
        Genome((listOf(genome.genes.last()) + genome.genes.dropLast(1)).toImmutableList())

    /**
     * What a centre-aware model would predict: the donors decide every slot they
     * resolve, and the plant in the middle keeps its own gene everywhere else.
     *
     * Not a second copy of the solver — it consumes the solver's own answer and
     * only fills the gaps, so the two can differ in exactly one way. Everything
     * it needs is still in the domain model: [GeneOutcome.Unchanged], the `?` in
     * `PredictedGenome.display`, and `successProbability` skipping unchanged
     * slots because "the receiving plant simply keeps its own gene" there.
     */
    private fun withCentre(centre: Genome, donorsOnly: PredictedGenome): PredictedGenome =
        PredictedGenome(
            donorsOnly.slots.mapIndexed { slot, outcome ->
                if (outcome.isUnchanged) GeneOutcome.of(centre.genes[slot]) else outcome
            }.toImmutableList()
        )

    /**
     * Every multiset of 1..[GeneticsRules.DEFAULT_MAX_DONORS] genes a single
     * slot can face, handed over as donors that carry that gene in all six
     * slots.
     *
     * Uniform donors are what make the reduction exact: with all six slots
     * carrying the same multiset, one `crossbreed` call tests that multiset six
     * times over, and slot independence extends the result to every mixed
     * planter that induces it.
     */
    private fun forEachSlotMultiset(action: (List<Genome>) -> Unit) {
        val genes = Gene.entries

        fun walk(index: Int, used: Int, donors: List<Genome>) {
            if (index == genes.size) {
                if (donors.isNotEmpty()) action(donors)
                return
            }
            for (copies in 0..(GeneticsRules.DEFAULT_MAX_DONORS - used)) {
                walk(index + 1, used + copies, donors + List(copies) { uniform(genes[index]) })
            }
        }

        walk(0, 0, emptyList())
    }

    private fun uniform(gene: Gene): Genome =
        Genome.of(gene, gene, gene, gene, gene, gene)

    private companion object {
        const val TOLERANCE = 1e-9

        /**
         * Rules whose threshold sits one step above a green donor's weight —
         * the smallest change that makes an unresolved slot reachable, and so
         * makes the plant in the middle a decision.
         *
         * [GeneticsRules] accepts this: its `init` constrains the weights and
         * the donor cap, not the relationship between the threshold and either.
         */
        val THRESHOLD_ABOVE_GREEN = GeneticsRules(
            threshold = GeneticsRules.DEFAULT_GREEN_WEIGHT + 1,
        )

        /**
         * Multisets of size 1..8 over 5 gene types: `C(8 + 5, 5) - 1 = 1286`,
         * the empty one removed. Asserted so the sweep cannot quietly shrink.
         */
        const val SLOT_MULTISETS = 1286
    }
}
