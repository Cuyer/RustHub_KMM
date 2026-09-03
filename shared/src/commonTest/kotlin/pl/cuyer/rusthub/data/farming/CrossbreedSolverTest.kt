package pl.cuyer.rusthub.data.farming

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrossbreedSolverTest {

    private val solver = CrossbreedSolver()

    // ------------------------------------------------------ crossbreed rules

    /**
     * A plant defends what it already holds: the donors have to *outweigh* the
     * gene in a slot, not merely reach a fixed bar. One green weighs 3, which
     * ties a green centre and loses to a red one, so a lone green donor takes
     * nothing from anybody.
     */
    @Test
    fun aLoneGreenDonorCannotTakeASlot() {
        assertEquals("YYYYYY", crossbreed(centre = "YYYYYY", "GGGGGG").display)
        assertEquals("WWWWWW", crossbreed(centre = "WWWWWW", "GGGGGG").display)
    }

    @Test
    fun twoOfAKindTakeASlotFromAnything() {
        assertEquals("GGGGGG", crossbreed(centre = "YYYYYY", "GGGGGG", "GGGGGG").display)
        assertEquals("GGGGGG", crossbreed(centre = "WWWWWW", "GGGGGG", "GGGGGG").display)
    }

    @Test
    fun oneRedBeatsOneGreenButNotAnotherRed() {
        assertEquals("WWWWWW", crossbreed(centre = "GGGGGG", "WWWWWW").display)
        // 5 does not exceed 5, so a red slot holds against a single red donor.
        assertEquals("XXXXXX", crossbreed(centre = "XXXXXX", "WWWWWW").display)
    }

    @Test
    fun oneRedBeatsOneGreenDonor() {
        val outcome = crossbreed(centre = "YYYYYY", "WWWWWW", "GGGGGG")

        assertEquals("WWWWWW", outcome.display)
        assertTrue(outcome.isDeterministic)
    }

    @Test
    fun twoGreensBeatOneRed() {
        val outcome = crossbreed(centre = "YYYYYY", "WWWWWW", "GGGGGG", "GGGGGG")

        assertEquals("GGGGGG", outcome.display)
        assertTrue(outcome.isDeterministic)
    }

    @Test
    fun twoRedsBeatTwoGreens() {
        val outcome = crossbreed(centre = "YYYYYY", "WWWWWW", "WWWWWW", "GGGGGG", "GGGGGG")

        assertEquals("WWWWWW", outcome.display)
        assertTrue(outcome.isDeterministic)
    }

    /**
     * Tied donors share the slot and the game rolls between them — but only once
     * they have cleared the centre. Two greens against two others is 6 apiece,
     * which beats any centre; one against one is 3 apiece, which beats none.
     */
    @Test
    fun tiedDonorsRollOnlyOnceTheyHaveClearedTheCentre() {
        val rolled = crossbreed(centre = "WWWWWW", "GGGGGG", "GGGGGG", "YYYYYY", "YYYYYY")

        assertEquals("[GY][GY][GY][GY][GY][GY]", rolled.display)
        rolled.slots.forEach { slot ->
            assertEquals(listOf(Gene.GROWTH, Gene.YIELD), slot.candidates)
        }

        // The same tie at half the weight cannot take the slot at all.
        assertEquals("HHHHHH", crossbreed(centre = "HHHHHH", "GGGGGG", "YYYYYY").display)
    }

    @Test
    fun twoDifferentRedsTieOverAGreenCentre() {
        val outcome = crossbreed(centre = "GGGGGG", "WWWWWW", "XXXXXX")

        assertEquals("[WX][WX][WX][WX][WX][WX]", outcome.display)
        outcome.slots.forEach { slot ->
            assertEquals(listOf(Gene.WATER, Gene.EMPTY), slot.candidates)
        }
    }

    /** No donors, nothing to outweigh anything: the plant keeps its own genes. */
    @Test
    fun noDonorsLeavesThePlantExactlyAsItWas() {
        val outcome = solver.crossbreed(emptyList(), genome("GYHWXG"))

        assertEquals("GYHWXG", outcome.display)
        assertTrue(outcome.isDeterministic)
        assertFalse(outcome.hasUnchangedSlots)
    }

    // ------------------------------------------------------- integer weights

    @Test
    fun solverPicksTheBruteForceOptimumOverEveryDonorMultiset() = runBlocking {
        val target = GeneTarget.Temperate
        val pool = deepPool()
        assertTrue(pool.none { target.isSatisfiedBy(it.genome) })

        val multisets = donorMultisets(pool)
        // A shallower pool would never reach the recursion depth at which an
        // inexact tally drifts, so pin the search space this test relies on.
        assertTrue(multisets.size > 5_000)

        val plan = assertNotNull(solver.solve(pool, target))
        assertTrue(plan.reachesTarget)
        assertEquals(1, plan.generations)

        // Nothing can beat a deterministic on-target genome in one round, so the
        // set of multisets producing one is the optimum by any ranking. Judged
        // against the plant the plan put in the middle, since that is what sets
        // the bar every donor set here has to clear — or against no plant at
        // all, which is the same question with the bar at its highest.
        val step = plan.steps.single()
        val centre = step.centre
        val optimal = multisets.filter { donors ->
            val outcome = solver.crossbreed(donors, centre)
            outcome.isDeterministic && outcome.bestCase()?.let(target::isSatisfiedBy) == true
        }
        assertTrue(optimal.isNotEmpty())
        assertTrue(optimal.size < multisets.size)

        val optimalKeys = optimal.map { it.key() }.toSet()
        assertTrue(optimalKeys.contains(step.donorGenomes().key()))
    }

    @Test
    fun stepOutcomesSurviveARecomputeFromScratch() = runBlocking {
        val plan = assertNotNull(solver.solve(deepPool(), GeneTarget.Temperate))
        assertTrue(plan.steps.isNotEmpty())

        plan.steps.forEach { step ->
            assertEquals(
                solver.crossbreed(step.donorGenomes(), step.centre).display,
                step.outcome.display,
            )
        }
    }

    /**
     * A step never asks for a plant the player does not have.
     *
     * The middle is one of the copies. A plan naming a genome there while also
     * listing it among the donors needs one more of it than the library holds,
     * and the player finds that out at the planter.
     */
    @Test
    fun aStepNeverNeedsMoreCopiesThanTheLibraryHolds() = runBlocking {
        val pools = listOf(
            listOf(clone("GGGHHH"), clone("HHHYYY"), clone("GYWXGH")),
            listOf(clone("GGGHHH", quantity = 2), clone("HHHYYY", quantity = 2)),
            deepPool(),
        )

        pools.forEach { pool ->
            val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))
            val owned = pool.associate { it.genome.symbols to it.quantity }

            plan.steps.forEach { step ->
                val needed = mutableMapOf<String, Int>()
                step.donors.forEach { needed[it.genome.symbols] = it.count }
                step.centre?.let { needed[it.symbols] = (needed[it.symbols] ?: 0) + 1 }

                needed.forEach { (symbols, count) ->
                    // Bred genomes are produced by an earlier step of the same
                    // plan, so the library's count does not bound them.
                    val held = owned[symbols] ?: return@forEach
                    assertTrue(
                        count <= held,
                        "Step ${step.index + 1} needs $count x $symbols, library holds $held",
                    )
                }
            }
        }
    }

    /**
     * A step names a middle plant exactly when one changes the outcome.
     *
     * `crossbreed(donors, null)` is that question asked directly: it bars every
     * slot at the heaviest gene a plant can hold, so a slot it leaves unresolved
     * is a slot some middle plant could have defended. Named centre and
     * unresolved slot therefore have to agree — a named centre with nothing to
     * defend is a requirement the game does not impose and a clone the player
     * loses for nothing, and an unnamed one with something to defend is a plan
     * that does not reproduce.
     */
    @Test
    fun aMiddlePlantIsNamedExactlyWhenItChangesTheOutcome() = runBlocking {
        val pools = listOf(
            deepPool(),
            listOf(clone("GGGHHH", quantity = 2), clone("HHHYYY", quantity = 2)),
            listOf(clone("GGGHHH"), clone("HHHYYY"), clone("GYWXGH"), clone("XGYWHG")),
            listOf(clone("GGGGGG", quantity = 2), clone("YYYYYY", quantity = 2)),
        )

        pools.forEach { pool ->
            val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))
            plan.steps.forEach { step ->
                val defensible = solver.crossbreed(step.donorGenomes(), null).hasUnchangedSlots
                assertEquals(
                    defensible,
                    step.centre != null,
                    "Step ${step.index + 1} of ${pool.map { it.genome.symbols }}",
                )
            }
        }
    }

    // -------------------------------------------------------- solver output

    @Test
    fun aPoolThatAlreadyHitsTheTargetNeedsNoSteps() = runBlocking {
        val pool = listOf(clone("GGGWWW"), clone("GYGYYY"), clone("GGGYYY"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        assertTrue(plan.steps.isEmpty())
        assertTrue(plan.reachesTarget)
        assertEquals("GGGYYY", plan.finalGenome?.symbols)
        assertEquals(0.0, plan.expectedRounds, absoluteTolerance = TOLERANCE)
    }

    @Test
    fun anEmptyPoolHasNoPlan() = runBlocking {
        assertNull(solver.solve(emptyList(), GeneTarget.Temperate))
    }

    @Test
    fun aCertainStepCostsExactlyOneRound() = runBlocking {
        val plan = assertNotNull(solver.solve(deepPool(), GeneTarget.Temperate))

        assertTrue(plan.reachesTarget)
        assertNotNull(plan.finalGenome)
        assertTrue(plan.isDeterministic)
        assertEquals(1.0, plan.expectedRounds, absoluteTolerance = TOLERANCE)
    }

    /**
     * A round with a slot still in contention is a round you may have to replant.
     *
     * A scavenged library rather than a tidy pair, because a tidy pair has no
     * ambiguity left to have: two clones settle every slot one way or the other
     * and the round is a certainty — see [theMiddlePlantIsChosenForWhatOnlyItCanHold].
     * Here two slots stay contested, four orderings can come out of it and two of
     * them are on target, so the round lands three times in five and the plan
     * costs more than the one round it takes to plant.
     */
    @Test
    fun anAmbiguousStepCostsMoreThanOneRound() = runBlocking {
        val pool = listOf(
            clone("GYWGHY"), clone("YGGWXH"), clone("HYGYWG"),
            clone("GGXYHY"), clone("WYHGGX"), clone("YHWGGY"),
        )

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        assertTrue(plan.reachesTarget)
        assertFalse(plan.isDeterministic)
        assertTrue(plan.expectedRounds > plan.generations)
    }

    /**
     * The middle plant is picked for what it can **keep**, not for how good it is.
     *
     * `YYYYYY` is the worst clone here against a 2G/2Y/2H target — four genes
     * short on its own — and it is the only plant in the library carrying a `Y`
     * at all, so it is the one that has to go in the middle. The other two then
     * disagree three against three in the slots it needs to hold, clear nothing,
     * and the round lands the target outright.
     *
     * Ranked by how good a plant it was, `YYYYYY` came last and was skipped as a
     * middle. The app planted it as a donor instead, where two copies weigh six
     * and tie every slot, and quoted a coin flip for a round that is a certainty.
     * `rustbreeder.com` gets this one right and the app did not.
     */
    @Test
    fun theMiddlePlantIsChosenForWhatOnlyItCanHold() = runBlocking {
        val pool = listOf(
            clone("GGHHHH", quantity = 2),
            clone("GGGGHH", quantity = 2),
            clone("YYYYYY", quantity = 2),
        )

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Cold))

        assertTrue(plan.reachesTarget)
        assertEquals(1, plan.steps.size, "took ${plan.steps.size} rounds for a one-round pool")
        val step = plan.steps.single()
        assertEquals("YYYYYY", step.centre?.symbols)
        assertEquals("GGYYHH", step.result?.symbols)
        assertEquals(1.0, step.successProbability, absoluteTolerance = TOLERANCE)
    }

    /**
     * Two clones that disagree in every slot cannot be blended.
     *
     * `GGGHHH` and `HHHYYY` tie `G` against `H` in the front half and `H`
     * against `Y` in the back, so slot by slot it reads as sixty-four genomes
     * with `GGGYYY` among them. One neighbour walk settles all six, and whichever
     * clone finishes first takes every slot — so the round is `GGGHHH` or
     * `HHHYYY` and there is no third answer.
     *
     * This used to be the fixture above, asserting a plan that reached `GGGYYY`
     * in a handful of rounds. It could never have worked, and the app quoted the
     * player an hour for it.
     */
    @Test
    fun correlatedSlotsCannotBeBlended() = runBlocking {
        val pool = listOf(clone("GGGHHH", quantity = 2), clone("HHHYYY", quantity = 2))

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        assertFalse(plan.reachesTarget, "quoted a plan for a genome no ordering produces")
        assertTrue(
            plan.finalGenome?.symbols in setOf("GGGHHH", "HHHYYY"),
            "landed on ${plan.finalGenome?.symbols}, which these donors cannot make",
        )
    }

    /**
     * Crossbreeding redistributes the genes the donors carry; it never mints one
     * nobody has. A library of pure G/Y clones therefore cannot reach a cold
     * biome target no matter how the planter is arranged.
     */
    @Test
    fun aTargetNeedingAGeneNoCloneCarriesIsUnreachable() = runBlocking {
        val pool = listOf(clone("GGGYYY"), clone("GGGYYX"))

        assertEquals(
            listOf(Gene.HARDINESS),
            GeneTarget.Cold.genesMissingFrom(pool.map { it.genome }),
        )

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Cold))

        assertFalse(plan.reachesTarget)
        assertTrue(plan.finalGenome?.genes?.none { it == Gene.HARDINESS } == true)
    }

    @Test
    fun aGeneEveryCloneCarriesIsNotReportedMissing() {
        val pool = listOf(genome("GGGHHH"), genome("YYYYYY"))

        assertTrue(GeneTarget.Cold.genesMissingFrom(pool).isEmpty())
    }

    /**
     * When nothing reachable beats what the player holds, the honest answer is
     * "you already have it" — not a 20-minute round that ends where it started.
     */
    @Test
    fun noStepsAreOfferedForAGenomeTheLibraryAlreadyHas() = runBlocking {
        val pool = listOf(clone("GGGYYY"), clone("GGGYYX"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Cold))

        assertEquals("GGGYYY", plan.finalGenome?.symbols)
        assertTrue(plan.steps.isEmpty())
        assertEquals(0.0, plan.expectedRounds, absoluteTolerance = TOLERANCE)
    }

    /**
     * A round is 20 minutes, and one that ends holding a genome the player
     * already has buys nothing — the plant gets cloned without a planter. The
     * search used to offer exactly that as a way of turning a single copy into a
     * plantable stack, which read as a real breeding step.
     */
    @Test
    fun noStepReproducesAGenomeThatStepAlreadyStartedWith() = runBlocking {
        val pool = listOf(clone("GGGHHH"), clone("HHHYYY"), clone("GHGHWX"), clone("HGWXHY"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        plan.steps.forEachIndexed { index, step ->
            val held = pool.map { it.genome.symbols } +
                plan.steps.take(index).mapNotNull { it.result?.symbols }
            val produced = assertNotNull(step.result).symbols
            assertFalse(
                produced in held,
                "Step ${index + 1} breeds $produced, which it already holds",
            )
        }
    }

    /**
     * A plan never ends below the best clone the player already holds.
     *
     * `GGYYWX` and `GGYYXW` sit two genes short of a 3G/3Y target, and nothing
     * here improves on them: the only green for the last two slots is on
     * `WWWWGY`, a single copy that weighs three and cannot take a slot off a
     * red. The search found nothing better and then offered the best thing it
     * *had* bred — `WWWWWX`, from `WWWWGY` beside `GGYYWX` — as a 20-minute
     * round ending six genes short of a target the library was already within
     * two of. Alone in the library, `GGYYWX` got the honest "you already have
     * it"; the rule has to hold against the whole library, not only a duplicate.
     */
    @Test
    fun aPlanNeverEndsBelowTheBestCloneAlreadyHeld() = runBlocking {
        val target = GeneTarget.Temperate
        val pool = listOf(clone("GGYYWX"), clone("GGYYXW"), clone("WWWWGY"))
        val bestHeld = pool.maxOf { solver.score(it.genome, target) }

        val plan = assertNotNull(solver.solve(pool, target))

        val produced = assertNotNull(plan.finalGenome)
        assertTrue(
            plan.steps.isEmpty() || solver.score(produced, target) >= bestHeld,
            "breeds ${produced.symbols}, which scores below a clone already held",
        )
        // Nothing here can beat what is held, so there is nothing to breed.
        assertTrue(
            plan.steps.isEmpty(),
            "offered ${plan.steps.size} round(s) to reach ${produced.symbols}",
        )
        assertTrue(produced.symbols in setOf("GGYYWX", "GGYYXW"))
        assertFalse(plan.reachesTarget)
        assertEquals(0.0, plan.expectedRounds, absoluteTolerance = TOLERANCE)
    }

    /**
     * The same rule over libraries the search can and cannot improve on: a
     * plan with steps ends above every clone it started from, or it has none.
     * Strictly above — a round that ends level with a clone in hand is twenty
     * minutes for nothing. Only the end is judged: a round in the middle of a
     * plan is free to dip, because a genome that is no use on its own can be
     * the donor the next round needs.
     */
    @Test
    fun aBredGenomeAlwaysOutscoresTheLibraryItCameFrom() = runBlocking {
        val target = GeneTarget.Temperate
        val pools = listOf(
            listOf(clone("GGYYXW"), clone("WWWWGY"), clone("GGYYWX")),
            listOf(clone("GGYYWX", quantity = 2), clone("WWWWGY", quantity = 2)),
            listOf(clone("GGGHHH", quantity = 2), clone("HHHYYY", quantity = 2)),
            listOf(clone("GGGHHH"), clone("HHHYYY"), clone("GHGHWX"), clone("HGWXHY")),
            listOf(clone("GXXXWY", 3), clone("WGXXYX", 3), clone("YWWWGX", 3)),
            deepPool(),
        )

        pools.forEach { pool ->
            val plan = assertNotNull(solver.solve(pool, target))
            val bestHeld = pool.maxOf { solver.score(it.genome, target) }
            val produced = assertNotNull(plan.finalGenome)
            assertTrue(
                plan.steps.isEmpty() || solver.score(produced, target) > bestHeld,
                "${pool.map { it.genome.symbols }} bred ${produced.symbols} below its own library",
            )
        }
    }

    /**
     * Two plants of one genome are one placement of two, not two placements of
     * one. They used to render as two rows once a bred genome duplicated
     * something already in the pool, which reads as needing four plants when
     * three will do.
     */
    @Test
    fun aStepNeverListsTheSameGenomeAsTwoDonorPlacements() = runBlocking {
        val plan = assertNotNull(solver.solve(deepPool(), GeneTarget.Temperate))

        plan.steps.forEach { step ->
            val genomes = step.donors.map { it.genome.symbols }
            assertEquals(genomes.distinct().size, genomes.size, "Duplicate donor in $genomes")
        }
    }

    /**
     * Only four donors fit in the planter without touching, so a fifth is a
     * plant the player does not get back. Between two arrangements that score
     * the same and take the same time, the cheaper one wins — this pool used to
     * be answered with a five-donor final step.
     *
     * The reachable core is `GGGHHH`/`GGGGGG`/`YYYYYY` rather than the
     * `GGGHHH`/`HHHYYY` pair it started as: once rounds were costed over walk
     * orders that pair stopped reaching a 3G/3Y target at all — see
     * [correlatedSlotsCannotBeBlended] — and a pool with nothing to find cannot
     * say anything about which of two answers is preferred.
     */
    @Test
    fun anEquallyGoodStepIsPreferredWhenItStrandsNoDonors() = runBlocking {
        val pool = listOf(
            clone("GGGHHH"), clone("GGGGGG"), clone("YYYYYY"),
            clone("WXWXWX"), clone("XWXWXW"),
            clone("GHGHWX"), clone("YHYHXW"), clone("HGWXHY"), clone("WYHXGH"),
            clone("XHGWYH"), clone("HYWGXH"),
        )

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

        assertTrue(plan.steps.isNotEmpty())
        plan.steps.forEach { step ->
            assertEquals(
                0,
                step.crowdedDonors,
                "Step ${step.index + 1} strands ${step.crowdedDonors} donor(s) on an edge",
            )
            assertTrue(step.donorCount <= GeneticsRules.NON_ADJACENT_DONORS)
        }
    }

    /**
     * A plan can never contain a `?`, but for the opposite reason it used to.
     *
     * Every slot resolves: the donors take it, or the plant in the middle keeps
     * it. Both are concrete genes. `CentrePlantTest` carries the rule itself —
     * this only pins that nothing downstream ever sees an unknown slot.
     */
    @Test
    fun noStepEverHoldsAnUnknownSlot() = runBlocking {
        val plan = assertNotNull(solver.solve(deepPool(), GeneTarget.Temperate))

        plan.steps.forEach { step ->
            assertFalse(step.outcome.hasUnchangedSlots, "step ${step.index + 1} holds a `?`")
            assertNotNull(step.result)
        }
    }

    /**
     * The same pool always produces the same plan.
     *
     * Worth stating plainly what this does and does not prove. It runs the
     * concurrent solver repeatedly and checks the answer never moves, which is
     * the property a user experiences. It does **not** prove that folding
     * results in completion order rather than list order would be caught:
     * scrambling the fold order on this fixture was measured to produce an
     * identical plan every time, because no two candidates here tie on score,
     * expected rounds *and* stranded donors, so nothing depends on which is seen
     * first. An earlier version of this comment claimed otherwise.
     *
     * Order-independence is held by `awaitAll` returning in list order, and by
     * that alone — it is not currently pinned by a test. Constructing a fixture
     * with a genuine three-way tie across two branches would be fragile; making
     * the tie-break total on content instead would make the property structural.
     *
     * The pool is deliberately unreachable so every generation runs and the
     * concurrent path is exercised: it fans out to 1, then 8, then 8 branches.
     */
    @Test
    fun theSamePoolAlwaysProducesTheSamePlan() = runBlocking {
        val pool = listOf(
            clone("GXXXWY", 3), clone("WGXXYX", 3), clone("YWWWGX", 3), clone("WXXYXG", 3),
            clone("GWXYWX", 3), clone("XGXWYW", 3), clone("XWXWYG", 3), clone("YXGXXW", 3),
        )

        val first = assertNotNull(solver.solve(pool, GeneTarget.Temperate))
        assertFalse(first.reachesTarget, "pool must exercise every generation")

        repeat(4) {
            val again = assertNotNull(solver.solve(pool, GeneTarget.Temperate))

            assertEquals(first.id, again.id)
            assertEquals(first.finalGenome?.symbols, again.finalGenome?.symbols)
            assertEquals(first.score, again.score, absoluteTolerance = TOLERANCE)
            assertEquals(first.expectedRounds, again.expectedRounds, absoluteTolerance = TOLERANCE)
            assertEquals(
                first.steps.map { step -> step.donors.map { it.genome.symbols to it.count } },
                again.steps.map { step -> step.donors.map { it.genome.symbols to it.count } },
            )
        }
    }

    // ----------------------------------------------------------- gene strings

    @Test
    fun geneStringsTolerateCaseAndWhitespace() {
        assertEquals("GGGYYY", Genome.parseOrNull("gggyyy")?.symbols)
        assertEquals("GGGYYY", Genome.parseOrNull("  GGG YYY  ")?.symbols)
        assertEquals("GHWXYG", Genome.parseOrNull("\tghwxyg\n")?.symbols)
    }

    @Test
    fun geneStringsRejectWrongLengthAndUnknownLetters() {
        assertNull(Genome.parseOrNull(""))
        assertNull(Genome.parseOrNull("GGGYY"))
        assertNull(Genome.parseOrNull("GGGYYYY"))
        assertNull(Genome.parseOrNull("GGGYYZ"))
        assertNull(Genome.parseOrNull("GGG123"))
    }

    // -------------------------------------------------------------- fixtures

    private fun crossbreed(centre: String, vararg raw: String): PredictedGenome =
        solver.crossbreed(raw.map(::genome), genome(centre))

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")

    private fun clone(raw: String, quantity: Int = 1): CloneEntry =
        CloneEntry(id = raw, genome = genome(raw), quantity = quantity)

    /**
     * Twelve genomes with spare copies — deep enough that the solver adds to and
     * subtracts from its running tally thousands of times before answering.
     *
     * `GGGHHH` + `GGGGGG` + `HHHYYY` + `YYYYYY` resolves to `GGGYYY` outright,
     * and no single entry satisfies [GeneTarget.Temperate] on its own.
     */
    private fun deepPool(): List<CloneEntry> = listOf(
        clone("GGGHHH"),
        clone("GGGGGG", quantity = 3),
        clone("HHHYYY"),
        clone("YYYYYY", quantity = 3),
        clone("GYWXGH"),
        clone("WWXXGY"),
        clone("YGHWXG"),
        clone("XGYWHG"),
        clone("WYGXHY"),
        clone("HXWGYG"),
        clone("GWYHXY"),
        clone("XXWWGG"),
    )

    /**
     * Every donor multiset the solver may consider, enumerated exhaustively.
     *
     * Built from immutable lists rather than a running buffer so that it shares
     * no mechanism with the solver's incremental tally — this is the reference
     * the search is checked against, not a second copy of it.
     */
    private fun donorMultisets(pool: List<CloneEntry>): List<List<Genome>> {
        val all = mutableListOf<List<Genome>>()

        fun walk(start: Int, used: Int, picked: List<Genome>) {
            if (picked.isNotEmpty()) all.add(picked)
            if (used == GeneticsRules.DEFAULT_MAX_DONORS) return
            for (index in start until pool.size) {
                val entry = pool[index]
                val maxCopies = minOf(
                    entry.quantity,
                    GeneticsRules.DEFAULT_MAX_DONORS - used,
                )
                for (copies in 1..maxCopies) {
                    walk(index + 1, used + copies, picked + List(copies) { entry.genome })
                }
            }
        }

        walk(0, 0, emptyList())
        return all
    }

    private fun BreedingStep.donorGenomes(): List<Genome> =
        donors.flatMap { placement -> List(placement.count) { placement.genome } }

    private fun List<Genome>.key(): List<String> = map(Genome::symbols).sorted()

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
