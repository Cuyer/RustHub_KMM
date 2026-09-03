package pl.cuyer.rusthub.data.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.farming.CrossbreedSolver.Companion.DEFAULT_BEAM_WIDTH
import pl.cuyer.rusthub.domain.model.farming.BreedingPlan
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.coroutines.CoroutineContext
import kotlin.math.max
import kotlin.math.min

/** Live progress from a running solve, for the UI to render while it works. */
@Immutable
data class SolverProgress(
    val generation: Int,
    val nodesVisited: Long,
    val bestSoFar: PredictedGenome?,
    val bestScore: Double,
)

/**
 * Finds the cheapest breeding path from the clones a player holds to a target
 * genome.
 *
 * ### Why this is not a simple loop
 *
 * Each of the 6 slots resolves independently, which suggests solving them one at
 * a time — but the donor set is **shared across all six**. Picking a donor to fix
 * slot 1 can wreck slot 4, and that coupling is what makes this combinatorial.
 * With donors capped at 8, a pool of 40 genomes has ~100 million distinct donor
 * subsets and ~377 million multisets; exhaustive enumeration is not viable on a
 * phone.
 *
 * So this is a depth-first branch & bound over donor multisets with an
 * incremental tally (add on descend, subtract on return, so each node costs
 * O(slots) rather than O(donors × slots)) and an admissible upper bound.
 *
 * How much that prunes depends entirely on the pool. A pool that reaches its
 * target returns at generation 1 having visited a few thousand nodes. A pool
 * that cannot — every genome mostly `W`/`X` but with a green in each slot, so
 * the bound stays optimistic while nothing good is ever found to raise the
 * cutoff — runs all three generations and visits tens of millions. Measured on
 * a phone: 28 such genomes took 56 seconds before the searches were run
 * concurrently.
 *
 * All work happens on [Dispatchers.Default]. Each generation's branches are
 * searched in parallel, which is where nearly all the time is — generation 1 is
 * one branch and roughly 4% of a hard solve, generations 2 and 3 are eight
 * independent searches each. It stays cancellable throughout: the node loop
 * checks the caller's job every few thousand nodes.
 */
class CrossbreedSolver(
    private val rules: GeneticsRules = GeneticsRules.Default,
) {

    private val plantingOrders = PlantingOrderPlanner(rules)

    /**
     * What a round can actually come out at, over walk orders rather than per
     * slot. Every quoted number goes through this — see [WalkOrderOutcomes] for
     * why the slot-by-slot reading it replaces was quoting impossibilities.
     */
    private val walkOrders = WalkOrderOutcomes()

    /**
     * Resolve one crossbreed round from a concrete list of donor plants.
     *
     * Exposed on its own because it is the rule the whole feature rests on, and
     * because it is what unit tests pin against the documented behaviours.
     *
     * A `null` [centre] asks the other question: what do these donors settle
     * *whatever* is in the middle. Slots they cannot settle come back as `?`,
     * because with no named plant there is genuinely nothing to put there.
     */
    fun crossbreed(donors: List<Genome>, centre: Genome?): PredictedGenome {
        val tally = IntArray(Gene.SLOTS * GENE_COUNT)
        donors.forEach { genome ->
            genome.genes.forEachIndexed { slot, gene ->
                tally[slot * GENE_COUNT + gene.ordinal] += rules.weightOf(gene)
            }
        }
        val masks = IntArray(Gene.SLOTS) { slot ->
            keepingCentre(tally, slot, centre)
        }
        return PredictedGenome.fromMasks(masks)
    }

    /**
     * How the solver ranks [genome] against [target].
     *
     * The plan-level rule that a round is only worth offering when it ends on
     * something better than the best clone already held is stated in terms of
     * this ranking, so a test of that rule has to be able to ask it.
     */
    internal fun score(genome: Genome, target: GeneTarget): Double = scoreOf(genome, target)

    /**
     * One slot, with the middle plant holding it unless the donors take it.
     *
     * A slot the donors cannot take is not a `?` — the plant in the middle is
     * chosen, so what it keeps there is known.
     *
     * With no middle plant named the bar is [GeneticsRules.highestBar], the most
     * any plant could defend with, and a slot under it resolves to 0: no plant
     * is holding it, so nothing is known about it. That is what makes a
     * no-centre arrangement checkable — every slot has to be settled outright,
     * and [RoundSearch.record] drops the ones that are not.
     */
    private fun keepingCentre(tally: IntArray, slot: Int, centre: Genome?): Int {
        if (centre == null) return resolve(tally, slot * GENE_COUNT, rules.highestBar)
        val gene = centre.genes[slot]
        val taken = resolve(tally, slot * GENE_COUNT, rules.barFor(gene))
        return if (taken == 0) gene.bit else taken
    }

    /**
     * Whether the plant in the middle changes anything for these donors.
     *
     * False when every slot's heaviest donor tally clears
     * [GeneticsRules.highestBar] — then no plant defends anywhere, the round
     * resolves identically for all five genes it could hold in each slot, and
     * naming one would be a requirement the game does not impose.
     */
    private fun centreMatters(tally: IntArray): Boolean {
        val bar = rules.highestBar
        for (slot in 0 until Gene.SLOTS) {
            val base = slot * GENE_COUNT
            var best = 0
            for (gene in 0 until GENE_COUNT) {
                val value = tally[base + gene]
                if (value > best) best = value
            }
            if (best <= bar) return true
        }
        return false
    }

    /** The donor tally an arrangement produces, rebuilt from its pool indices. */
    private fun tallyOf(pool: List<CloneEntry>, donorCounts: IntArray): IntArray {
        val tally = IntArray(Gene.SLOTS * GENE_COUNT)
        donorCounts.forEachIndexed { index, count ->
            if (count <= 0) return@forEachIndexed
            pool[index].genome.genes.forEachIndexed { slot, gene ->
                tally[slot * GENE_COUNT + gene.ordinal] += rules.weightOf(gene) * count
            }
        }
        return tally
    }

    /**
     * Search for a plan reaching [target] from [pool].
     *
     * @param maxGenerations how many crossbreed rounds deep to search. Each extra
     *   generation multiplies the work by roughly [beamWidth].
     * @param beamWidth how many distinct intermediate genomes to carry forward
     *   from each generation.
     */
    suspend fun solve(
        pool: List<CloneEntry>,
        target: GeneTarget,
        maxGenerations: Int = DEFAULT_MAX_GENERATIONS,
        beamWidth: Int = DEFAULT_BEAM_WIDTH,
        onProgress: ((SolverProgress) -> Unit)? = null,
    ): BreedingPlan? = withContext(Dispatchers.Default) {
        val distinctPool = dedupe(pool)
        if (distinctPool.isEmpty()) return@withContext null

        val context = currentCoroutineContext()

        // A genome already in the library that satisfies the target needs no work.
        //
        // The best one, not the first one. A target is an "at least", so several
        // clones can clear it at once — `GGGGHH` and `HHHHHH` both clear `2H`,
        // and every all-green clone clears an unconstrained target — and taking
        // whichever the library happened to list first is how a player holding
        // `HHHHHH`, `YYYYYY` and `GGGGGG` was told six hardiness was the best
        // clone they could reach.
        bestHeld(distinctPool.filter { target.isSatisfiedBy(it.genome) }, target)
            ?.let { existing -> return@withContext heldPlan(target, existing.genome) }

        // The bar a bred genome has to clear to be worth a round at all: the
        // best clone the player already holds. A round is twenty minutes; one
        // ending level with a plant already in the library buys nothing, and
        // one ending below it is twenty minutes spent going backwards — see
        // `worthOffering` below.
        val heldScore = distinctPool.maxOf { scoreOf(it.genome, target) }

        // Cost the plan by what its misses are worth, not by replanting one
        // arrangement and binning everything else — see [AdaptiveRounds]. The
        // valuation is bounded from above by the old number and returns null
        // rather than a guess when it cannot finish, so the search below stays
        // the answer for everything it does not improve.
        //
        // It used to return here outright, which quietly made the valuation the
        // planner rather than the cost model. It prices only
        // `ADAPTIVE_CENTRES` middle plants where the search below tries
        // `CENTRE_CANDIDATES`, so a round that needs the middle the valuation
        // skipped was answered with a gamble while a certainty sat one candidate
        // away. Both now run and the better one is kept.
        val adaptive = AdaptiveRounds(
            target = target,
            arrangementsOf = { candidates -> arrangementsFor(candidates, target, context) },
        ).plan(distinctPool, context)?.let { (rounds, line) ->
            adaptivePlan(target, rounds, line)
        }

        var branches = listOf(Branch(pool = distinctPool, steps = emptyList()))
        var best: Branch? = null
        var nodesTotal = 0L

        for (generation in 1..maxGenerations) {
            val nextBranches = mutableListOf<Branch>()
            context.ensureActive()

            // Each branch's search is self-contained — its tally, its chosen
            // counts and its result set are all per-instance, and the solver
            // itself holds nothing but read-only rules — so the whole generation
            // runs at once. This is where the time is: generation 1 explores a
            // single branch and costs about 4% of a hard solve, while
            // generations 2 and 3 are eight independent searches apiece.
            // One search per (branch, middle plant): the bar is per-slot and the
            // middle plant sets it, so a different plant in the middle is a
            // different search rather than another node inside one. "Any plant"
            // is one of them — see `centresFor`.
            val searched = branches.flatMap { branch ->
                centresFor(branch.pool, target).map { centre -> branch to centre }
            }.map { (branch, centre) ->
                async(searchDispatcher) {
                    Triple(
                        branch,
                        centre,
                        RoundSearch(branch.pool, target, beamWidth, context, centre)
                            .apply { run() },
                    )
                }
            }.awaitAll()

            // Folded back in the order the branches were listed, not the order
            // they happened to finish. `awaitAll` preserves that order, which is
            // what keeps `best` and the beam identical to the sequential search:
            // the plan does not change, only how long it takes to find.
            for ((branch, centre, search) in searched) {
                nodesTotal += search.nodes

                for (result in search.results()) {
                    val step = buildStep(
                        index = branch.steps.size,
                        pool = branch.pool,
                        donorCounts = result.donorCounts,
                        outcome = result.outcome,
                        target = target,
                        centre = centre,
                    )
                    val produced = step.result ?: continue
                    // A round that ends holding a genome this branch already has
                    // is 20 minutes for nothing. It used to be proposed anyway,
                    // as a way of turning one copy into a plantable stack — but
                    // the player clones a plant they own without crossbreeding
                    // it, so that was never a step worth waiting for.
                    if (branch.pool.any { it.genome.symbols == produced.symbols }) continue
                    val candidate = Branch(
                        pool = branch.pool + bredEntry(produced, generation, branch.steps.size),
                        steps = branch.steps + step,
                    )
                    // A round is an answer when it ends on target, or on
                    // something better than the best clone already held. Being
                    // merely new used to be enough: on a library the search
                    // could not improve, the "best" plan it found was one round
                    // ending six genes short of a target the player was already
                    // within two of, offered as though it were progress. On
                    // target is worth offering in its own right because an
                    // unconstrained target ranks by balance, so a god clone can
                    // score below a near miss that still carries a red.
                    //
                    // Every candidate is carried forward regardless: a genome
                    // that is no use on its own can be the donor a later round
                    // needs.
                    val worthOffering = target.isSatisfiedBy(produced) ||
                        scoreOf(produced, target) > heldScore
                    if (worthOffering && (best == null || candidate.isBetterThan(best, target))) {
                        best = candidate
                    }
                    nextBranches += candidate
                }

                onProgress?.invoke(
                    SolverProgress(
                        generation = generation,
                        nodesVisited = nodesTotal,
                        bestSoFar = best?.steps?.lastOrNull()?.outcome,
                        bestScore = best?.let { scoreOf(it.finalGenome(), target) } ?: 0.0,
                    )
                )
            }

            // Target reached — no deeper generation can beat a shorter path that
            // already succeeds, because expected rounds only grow.
            val reached = best
            val reachedGenome = reached?.finalGenome()
            if (reachedGenome != null && target.isSatisfiedBy(reachedGenome)) {
                return@withContext preferred(adaptive, reached.toPlan(target))
            }

            if (nextBranches.isEmpty()) break
            branches = nextBranches
                .distinctBy { it.finalGenome()?.symbols }
                .sortedByDescending { scoreOf(it.finalGenome(), target) }
                .take(beamWidth)
        }

        // Nothing bred beats what the player already holds, so every round found
        // ends level with the library or below it. The honest answer is the
        // clone they have, not a plan for breeding something worse.
        val bestBranch = best ?: run {
            val held = bestHeld(distinctPool, target) ?: return@withContext adaptive
            return@withContext preferred(adaptive, heldPlan(target, held.genome))
        }

        preferred(adaptive, bestBranch.toPlan(target))
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Plants worth putting in the middle, `null` — "any plant" — first.
     *
     * The middle plant is a real choice: it sets the bar in every slot and keeps
     * whatever the donors cannot take off it. Trying every clone would multiply
     * the search by the size of the library, so this takes the few whose genes
     * are worth keeping — the ones that already serve the target best.
     *
     * The `null` candidate is a different search rather than a fifth clone. It
     * bars every slot at [GeneticsRules.highestBar] and keeps only arrangements
     * that settle all six outright, which buys two things a named centre cannot:
     * the round needs no spare copy of anything, so every clone in the library
     * stays available as a donor, and the plan can say "any plant" instead of
     * asking the player to sacrifice their best one to a slot that gets
     * overwritten.
     *
     * It is listed first so that when it ties a named centre on score and
     * rounds, it is the one kept — `isBetterThan` holds on to whatever it saw
     * first, and of two equal plans the one tying up fewer good clones is the
     * one to hand the player.
     */
    private fun centresFor(pool: List<CloneEntry>, target: GeneTarget): List<Genome?> {
        val genomes = pool.map { it.genome }
        // The best plant and the most useful middle are different questions, and
        // ranking on the first alone loses rounds outright. A pool of `GGHHHH`,
        // `GGGGHH` and `YYYYYY` aimed at 2G/2Y/2H scores `YYYYYY` **last** — it
        // is four genes short of the target on its own — yet it is the only
        // source of `Y` in the library, so it is the one plant that has to be in
        // the middle. The two `G`/`H` clones then disagree three-to-three in the
        // slots it needs to keep, clear nothing, and the round lands the target
        // outright. Ranked by score the app instead planted `YYYYYY` as a donor
        // and quoted a coin flip for a round that is a certainty.
        val complement = genomes.maxWithOrNull(
            compareBy<Genome> { centreValue(it, target, genomes) }
                // Stable among equals, so a pool always plans the same way.
                .thenByDescending { it.symbols }
        )
        return (listOf<Genome?>(null) + listOfNotNull(complement) +
            genomes.sortedByDescending { scoreOf(it, target) })
            .distinct()
            .take(CENTRE_CANDIDATES + 1)
    }

    /**
     * How much a plant is worth **in the middle**, as opposed to on its own.
     *
     * The middle plant's whole job is to hold on to what the donors cannot win,
     * so what matters is not how close it is to the target but how much of the
     * target it carries that nothing else in the library does. A gene no other
     * clone holds scores a full point per slot; one every clone holds scores
     * almost nothing, because any donor can supply it instead.
     */
    private fun centreValue(genome: Genome, target: GeneTarget, pool: List<Genome>): Double {
        var value = 0.0
        val ranking = target.ranking
        genome.genes.forEach { gene ->
            // Ranked, so that an unconstrained target — which desires nothing,
            // and would therefore value every possible middle at zero and pick
            // one by tiebreak — still asks the question this method exists to
            // answer.
            if (!ranking.isDesired(gene)) return@forEach
            val elsewhere = pool.count { other ->
                other.symbols != genome.symbols && other.genes.contains(gene)
            }
            value += 1.0 / (1.0 + elsewhere)
        }
        return value
    }

    /**
     * Candidate arrangements for one pool, for the valuation to price.
     *
     * The same beam the plan search uses, only wider: the valuation compares
     * arrangements on what their misses are worth, which the beam's heuristic
     * score does not know about, so it is given more of them to choose from.
     */
    private fun arrangementsFor(
        pool: List<CloneEntry>,
        target: GeneTarget,
        context: CoroutineContext,
    ): List<Arrangement> =
        // Two middle plants for the valuation, rather than the five the plan
        // search tries: the valuation already prices a sub-search per kept miss,
        // and multiplying that by the whole middle-plant choice is not
        // affordable. "Any plant" is one of the two because it is the case that
        // frees the rest of the library to be donors — dropping it would hide
        // the arrangements a player with one copy of everything can actually
        // plant, which is the common library rather than an edge case.
        centresFor(pool, target).take(ADAPTIVE_CENTRES).flatMap { centre ->
            RoundSearch(pool, target, ADAPTIVE_CANDIDATES, context, centre)
                .apply { run() }
                .results()
                .map { result ->
                    Arrangement(
                        donorCounts = result.donorCounts,
                        donorTotal = result.donorTotal,
                        outcome = result.outcome,
                        centre = centre,
                        donors = placementsOf(pool, result.donorCounts),
                    )
                }
        }

    /**
     * The valued line, as a plan.
     *
     * Each round keeps the honest per-planting odds from [buildStep] — the
     * chance *that* planting finishes — while the plan's total comes from the
     * valuation. The two answer different questions and neither is the other:
     * one planting either lands or does not, and the total is what it costs to
     * keep going, misses and all.
     */
    private fun adaptivePlan(
        target: GeneTarget,
        rounds: Double,
        line: List<AdaptiveStep>,
    ): BreedingPlan? {
        val steps = ordered(
            line.mapIndexed { index, step ->
                buildStep(
                    index = index,
                    pool = step.pool,
                    donorCounts = step.arrangement.donorCounts,
                    outcome = step.arrangement.outcome,
                    target = target,
                    centre = step.arrangement.centre,
                    // The genome the valuation planted this round for, and the
                    // one it added to the next round's pool. Rebuilding a
                    // favourite here instead would let a step report a result
                    // the round after it never receives as a donor.
                    aim = step.result,
                )
            },
            target,
        )
        val last = steps.lastOrNull() ?: return null
        val produced = last.result ?: return null

        return BreedingPlan(
            id = planId(target, steps),
            target = target,
            steps = steps.toImmutableList(),
            finalGenome = produced,
            finalOutcome = last.outcome,
            // A finite valuation *is* reachability: it is the number of rounds
            // to a genome on target, so the line stopping short of naming one
            // does not mean the player cannot get there.
            reachesTarget = rounds.isFinite(),
            score = scoreOf(produced, target),
            expectedRounds = rounds,
        )
    }

    /**
     * The better of the valuation's plan and the search's, or whichever exists.
     *
     * Compared on the **replant** cost — `Σ 1/P` over the steps — rather than on
     * `expectedRounds`, which the two arrive at differently: the valuation's
     * number is lowered by pricing what its misses are worth, the search's is
     * not, so comparing them directly would hand every tie to the valuation on
     * nothing but the way it was measured. Both plans still carry their own
     * `expectedRounds` for display; this only decides which is shown.
     *
     * Reaching the target comes first, because a plan that finishes at all beats
     * a cheaper one that does not, and a plan with no steps loses to any plan
     * with some — it is the "you already hold the best clone" answer, which is
     * only the answer when nothing can be bred.
     */
    private fun preferred(first: BreedingPlan?, second: BreedingPlan?): BreedingPlan? {
        val a = first ?: return second
        val b = second ?: return a
        if (a.reachesTarget != b.reachesTarget) return if (a.reachesTarget) a else b
        if (a.steps.isEmpty() != b.steps.isEmpty()) return if (a.steps.isEmpty()) b else a
        val costA = a.steps.sumOf { it.expectedAttempts }
        val costB = b.steps.sumOf { it.expectedAttempts }
        if (costA != costB) return if (costA < costB) a else b
        if (a.score != b.score) return if (a.score > b.score) a else b
        return a
    }

    /**
     * The clone worth the most against [target], or `null` when there is none.
     *
     * Stable among equals, so a library always answers the same whatever order
     * its clones were entered in. Shared by the "already on target" and "already
     * the best reachable" answers, which used to pick differently: one by this
     * comparison and the other by whichever equal clone was entered first.
     */
    private fun bestHeld(entries: List<CloneEntry>, target: GeneTarget): CloneEntry? =
        entries.maxWithOrNull(
            compareBy<CloneEntry> { scoreOf(it.genome, target) }
                .thenByDescending { it.genome.symbols }
        )

    /** The "you already hold it" answer: no rounds, and [genome] as the result. */
    private fun heldPlan(target: GeneTarget, genome: Genome): BreedingPlan = BreedingPlan(
        id = planId(target, emptyList()),
        target = target,
        steps = emptyList<BreedingStep>().toImmutableList(),
        finalGenome = genome,
        finalOutcome = certainOutcome(genome),
        reachesTarget = target.isSatisfiedBy(genome),
        score = scoreOf(genome, target),
    )

    private fun dedupe(pool: List<CloneEntry>): List<CloneEntry> =
        pool.groupBy { it.genome.symbols }
            .map { (_, entries) ->
                entries.first().copy(
                    quantity = min(entries.sumOf { it.quantity }, CloneEntry.MAX_QUANTITY)
                )
            }

    private fun bredEntry(genome: Genome, generation: Int, stepIndex: Int) = CloneEntry(
        id = "bred-$generation-$stepIndex-${genome.symbols}",
        genome = genome,
        quantity = CloneEntry.MAX_QUANTITY,
        source = CloneSource.BRED,
    )

    private fun certainOutcome(genome: Genome): PredictedGenome =
        PredictedGenome.fromMasks(IntArray(Gene.SLOTS) { genome.genes[it].bit })

    /**
     * Which genes take a slot, or 0 when none of them clears [bar].
     *
     * Two steps rather than one running comparison, because the two questions
     * are separate under the defended bar: *what is the heaviest gene here*, and
     * *is that enough to take the slot off the plant already holding it*. Every
     * gene tied at the top shares the slot, and the game rolls between them.
     */
    private fun resolve(tally: IntArray, base: Int, bar: Int): Int {
        var best = 0
        for (gene in 0 until GENE_COUNT) {
            val value = tally[base + gene]
            if (value > best) best = value
        }
        if (best <= bar) return 0

        var mask = 0
        for (gene in 0 until GENE_COUNT) {
            if (tally[base + gene] == best) mask = mask or (1 shl gene)
        }
        return mask
    }

    /**
     * Assemble one round from the donors the search settled on, around [centre].
     *
     * The receiving plant contributes nothing to the tally — the crossbreed is
     * computed from the donors alone — but it is still an input: it sets the bar
     * per slot and keeps the slots the donors cannot take. So the round is
     * described by the pair, and the middle plant is carried on the step rather
     * than left to the player to pick.
     *
     * Unless it is not an input at all. A search run against a named centre can
     * still land on donors that overwhelm every slot, and then the name is
     * wrong twice over: it reads as a requirement the game does not impose, and
     * it spends the library's best clone on the position that gets overwritten.
     * So the centre is dropped here whenever [centreMatters] says the round
     * resolves the same without it — the outcome is untouched, because that is
     * exactly what "does not matter" means.
     */
    private fun buildStep(
        index: Int,
        pool: List<CloneEntry>,
        donorCounts: IntArray,
        outcome: PredictedGenome,
        target: GeneTarget,
        centre: Genome?,
        aim: Genome? = null,
    ): BreedingStep {
        val donors = placementsOf(pool, donorCounts)

        // A round that can roll the target is always the last round of its plan:
        // `solve` returns as soon as a branch reaches it, and no genome scores
        // higher than one that does. So aiming this round at the target — and
        // costing it at the odds of landing on *any* arrangement of it — never
        // hands an ordering-sensitive genome to a later round as a donor.
        //
        // Aiming it at `bestCase` instead is what made the planner quote 64
        // rounds where 36 would do: `bestCase` prefers G to Y to H whatever the
        // player asked for, so six `[GYH]` slots read as `GGGGGG`, a genome
        // that misses a 3G/3Y target the same slots hit 20 times in 729.
        val (result, probability) = aimOf(donors, outcome, target, aim)

        return BreedingStep(
            index = index,
            donors = donors.toImmutableList(),
            outcome = outcome,
            result = result,
            successProbability = probability,
            centre = centre?.takeIf { centreMatters(tallyOf(pool, donorCounts)) },
        )
    }

    /**
     * The genome a round is planted for, and how often it comes out.
     *
     * Read off the walk-order distribution wherever there is one, so both halves
     * are restricted to genomes the round can actually produce. That restriction
     * is the point: `PredictedGenome.bestCase` picks a favourite gene per slot
     * independently, and six correlated `[GY]` slots have no arrangement that
     * gives it — the round comes out at one of two genomes and the app used to
     * name a third and quote odds for it.
     *
     * The finishing round takes the whole composition, since every arrangement
     * of it ends the plan; a round breeding a donor takes one named genome and
     * the chance of that one, because slot order is what the next round crosses.
     * [aim] is the valuation's own pick for that donor — the miss it decided was
     * worth carrying — and it wins when the round can produce it, so the genome
     * the step reports is the genome the next step was costed against.
     */
    private fun aimOf(
        donors: List<DonorPlacement>,
        outcome: PredictedGenome,
        target: GeneTarget,
        aim: Genome?,
    ): Pair<Genome?, Double> {
        val outcomes = walkOrders.of(donors, outcome)
            // No distribution to read: a slot the donors never settled, or more
            // contested donors than the walk will enumerate. The slot-by-slot
            // reading is wrong in the ways this method exists to fix, but it is
            // what shipped and it is bounded, so it stays as the fallback.
            ?: return outcome.matching(target).let { match ->
                (match?.genome ?: outcome.bestCase()) to
                    (match?.probability ?: outcome.successProbability)
            }

        outcomes.likeliest { target.isSatisfiedBy(it) }?.let { landed ->
            return landed to outcomes.chanceOf { target.isSatisfiedBy(it) }
        }
        val carried = aim?.takeIf { outcomes.chances.containsKey(it) }
            ?: outcomes.chances.keys.maxWithOrNull(
                // Best genome the round can reach, and among equals the one
                // sorting first so a pool always plans the same way.
                compareBy<Genome> { scoreOf(it, target) }.thenByDescending { it.symbols }
            )
        return carried to (carried?.let { outcomes.chances[it] } ?: 0.0)
    }

    /** The donors an arrangement puts in, as placements rather than pool indices. */
    private fun placementsOf(pool: List<CloneEntry>, donorCounts: IntArray): List<DonorPlacement> =
        // `mapIndexedNotNull` is not generated for primitive arrays, so build the
        // list explicitly rather than boxing the whole thing just to filter it.
        buildList {
            donorCounts.forEachIndexed { poolIndex, count ->
                if (count > 0) add(DonorPlacement(pool[poolIndex].genome, count))
            }
        }

    /**
     * Fill in each step's planting order.
     *
     * Done once a plan is settled rather than inside [buildStep]: the order is
     * an exact search over the donor multiset, which is cheap for the two or
     * three steps of a finished plan and ruinous for the thousands of candidate
     * steps the beam builds and throws away.
     */
    private fun ordered(steps: List<BreedingStep>, target: GeneTarget): List<BreedingStep> =
        steps.map { step -> step.copy(plantingOrder = plantingOrders.order(step, target)) }

    private fun scoreOf(genome: Genome?, target: GeneTarget): Double {
        if (genome == null) return Double.NEGATIVE_INFINITY
        return scoreMasks(IntArray(Gene.SLOTS) { genome.genes[it].bit }, target)
    }

    /**
     * A partial path: the plants available after [steps], and the steps taken.
     *
     * [pool] is distinct by genome. It starts that way from [dedupe] and stays
     * that way because a step producing a genome already in it is skipped — which
     * is what keeps [buildStep] from listing the same genome as two separate
     * donor placements instead of one placement of two plants.
     */
    private inner class Branch(
        val pool: List<CloneEntry>,
        val steps: List<BreedingStep>,
    ) {
        fun finalGenome(): Genome? = steps.lastOrNull()?.result

        /**
         * Prefer the higher-scoring genome, then fewer *expected* rounds — that
         * is what determines how long the player waits — then fewer donors left
         * crowded, and last fewer plants overall.
         *
         * Crowding ranks below waiting time on purpose: a donor lost to an edge
         * costs one plant, where an extra expected round costs twenty minutes.
         * It ranks above nothing at all, though, because two plans that take the
         * same time are not equally cheap if one of them eats its own donors.
         *
         * Plant count is last but it is not optional. Since "any plant" became a
         * middle-plant candidate in its own right, two plans reaching the same
         * genome in the same time can differ by two whole plants — a round that
         * overwhelms every slot needs donors heavy enough to do it, where one
         * defending a chosen middle can get there with fewer. Without this the
         * bigger arrangement wins on nothing but being listed first.
         *
         * A full tie leaves `best` where it is, which is what makes the "any
         * plant" candidate worth listing first: same score, same rounds, same
         * plants, and it does not tie up a clone the player wants to keep.
         */
        fun isBetterThan(other: Branch?, target: GeneTarget): Boolean {
            if (other == null) return true
            val mine = scoreOf(finalGenome(), target)
            val theirs = scoreOf(other.finalGenome(), target)
            if (mine != theirs) return mine > theirs
            if (expectedRounds() != other.expectedRounds()) {
                return expectedRounds() < other.expectedRounds()
            }
            if (crowdedDonors() != other.crowdedDonors()) {
                return crowdedDonors() < other.crowdedDonors()
            }
            return plantsUsed() < other.plantsUsed()
        }

        fun expectedRounds(): Double = steps.sumOf { it.expectedAttempts }

        fun crowdedDonors(): Int = steps.sumOf { it.crowdedDonors }

        /**
         * Plants this plan puts in the ground, middles included.
         *
         * The middle counts whether or not it is named: an unnamed one is still
         * a plant the player has to have, it just does not have to be a
         * particular one.
         */
        fun plantsUsed(): Int = steps.sumOf { it.donorCount + 1 }

        fun toPlan(target: GeneTarget): BreedingPlan {
            val genome = finalGenome()
            return BreedingPlan(
                id = planId(target, steps),
                target = target,
                steps = ordered(steps, target).toImmutableList(),
                finalGenome = genome,
                finalOutcome = steps.lastOrNull()?.outcome
                    ?: PredictedGenome.fromMasks(IntArray(Gene.SLOTS)),
                reachesTarget = genome != null && target.isSatisfiedBy(genome),
                score = scoreOf(genome, target),
            )
        }
    }

    private fun planId(target: GeneTarget, steps: List<BreedingStep>): String =
        buildString {
            append(target.growth).append(target.yield).append(target.hardiness)
            steps.forEach { step ->
                append('-')
                step.donors.forEach { append(it.genome.symbols).append('x').append(it.count) }
            }
        }

    // -------------------------------------------------------------- scoring

    /**
     * Score a resolved genome.
     *
     * Deliberately **slot-separable** apart from one bounded composition term.
     * That separability is what lets [RoundSearch] compute a tight admissible
     * bound; a score that mixed slots arbitrarily would force the bound down to
     * a useless constant.
     */
    private fun scoreMasks(masks: IntArray, target: GeneTarget): Double {
        var value = 0.0
        val greenCounts = DoubleArray(Gene.GREEN_COUNT)

        for (slot in 0 until Gene.SLOTS) {
            val mask = masks[slot]
            value += slotValue(mask)
            if (mask != 0 && mask and RED_MASK == 0) {
                val bits = countBits(mask)
                for (gene in 0 until Gene.GREEN_COUNT) {
                    if (mask and (1 shl gene) != 0) greenCounts[gene] += 1.0 / bits
                }
            }
        }

        // Reward closeness to the requested composition. Only shortfall counts:
        // a target of "2 hardiness" means *at least* 2, and must not penalise the
        // remaining four slots for being G or Y.
        //
        // This term is also the **only** place a target gene is paid for, and it
        // is capped at `target.total` by construction — `wanted - greenCounts` is
        // floored at zero, so a copy beyond the requested count adds nothing. That
        // cap is the point. [slotValue] used to pay `VALUE_DESIRED` for every copy
        // of a named gene on top of this, so a fourth, fifth and sixth `H` against
        // a target of `2H` each scored as much as the two that were asked for, and
        // `HHHHHH` outranked `GGGGHH` — six hardiness where two is plenty and the
        // other four slots could have been growth.
        //
        // Against [GeneTarget.ranking] rather than the target itself, which
        // differ only for the unconstrained one: a target naming no gene has
        // nothing to be close *to*, so this term vanishes and the ranking falls
        // back to counting greens — which makes `GGGGGG` and `GGGYYY` equally
        // good answers to "give me a good clone". They are not. See the KDoc
        // there; satisfaction still uses the target the player set.
        val ranking = target.ranking
        var shortfall = 0.0
        for (gene in 0 until Gene.GREEN_COUNT) {
            val wanted = ranking.countOf(Gene.entries[gene])
            if (wanted > 0) shortfall += max(0.0, wanted - greenCounts[gene])
        }
        return value + COMPOSITION_WEIGHT * (ranking.total - shortfall)
    }

    /**
     * What a resolved slot is worth **before** the target is consulted.
     *
     * Target-independent on purpose: what the player asked for is priced once,
     * by the capped composition term in [scoreMasks], and pricing it here as
     * well is what made surplus copies of a named gene look as good as the ones
     * that were named. Within the requested count the two readings agree to the
     * decimal — a gene the target wants is still worth
     * `GREEN_VALUES[…] + COMPOSITION_WEIGHT` — so this is a cap on surplus, not
     * a re-tune of the search.
     *
     * The greens are not interchangeable, which is the second half of the same
     * fix. `G` and `Y` change what a plant is worth — how fast it comes back and
     * how much it gives — while `H` only blunts the environment, and blunts it
     * about as well at two copies as at six. So a slot the target has no opinion
     * on is worth less as `H` than as `G` or `Y`, and a library of `GGGGGG`,
     * `YYYYYY` and `HHHHHH` no longer reports all three as equally good clones.
     */
    private fun slotValue(mask: Int): Double {
        if (mask == 0) return VALUE_UNCHANGED
        val bits = countBits(mask)
        if (mask and RED_MASK != 0) {
            return if (bits == 1) VALUE_BAD else VALUE_MIXED_BAD
        }
        var sum = 0.0
        for (gene in 0 until Gene.GREEN_COUNT) {
            if (mask and (1 shl gene) != 0) sum += GREEN_VALUES[gene]
        }
        return sum / bits - if (bits > 1) AMBIGUITY_PENALTY else 0.0
    }

    private fun countBits(mask: Int): Int {
        var m = mask
        var count = 0
        while (m != 0) {
            m = m and (m - 1)
            count++
        }
        return count
    }

    // ------------------------------------------------------------- the search

    private inner class RoundSearch(
        private val pool: List<CloneEntry>,
        private val target: GeneTarget,
        private val keep: Int,
        private val context: CoroutineContext,
        /**
         * The plant in the middle, whose genes both set the bar the donors have
         * to clear and fill every slot they cannot. Fixed for the whole search:
         * the bar is per-slot, so a different middle plant is a different search
         * rather than a different node in this one.
         *
         * `null` searches for arrangements that need no particular plant there —
         * every slot barred at [GeneticsRules.highestBar], and anything short of
         * settling all six thrown away by [record].
         */
        private val centre: Genome?,
    ) {
        private val size = pool.size

        private val bars = IntArray(Gene.SLOTS) { slot ->
            centre?.let { rules.barFor(it.genes[slot]) } ?: rules.highestBar
        }

        /** `[candidate][slot]` → gene ordinal. Flat arrays keep the hot loop tight. */
        private val genes = Array(size) { index ->
            IntArray(Gene.SLOTS) { slot -> pool[index].genome.genes[slot].ordinal }
        }

        /**
         * Copies of each clone available as donors.
         *
         * The plant in the middle is one of them, so its genome has a copy
         * withheld: a player holding a single `GGGYYY` cannot plant it in the
         * middle *and* in a corner, and a plan that asks them to is one they
         * cannot follow. [dedupe] merges duplicate genomes before the search, so
         * at most one entry ever matches.
         */
        private val quantities = IntArray(size) { index ->
            val spentOnCentre = if (pool[index].genome.symbols == centre?.symbols) 1 else 0
            min(max(pool[index].quantity - spentOnCentre, 0), rules.maxDonors)
        }
        private val tally = IntArray(Gene.SLOTS * GENE_COUNT)
        private val chosen = IntArray(size)
        // Matches the term it bounds — [scoreMasks] prices the ranking
        // composition, so a ceiling of the target's own total would sit *below*
        // the real score of an unconstrained solve and prune the optimum away.
        private val compositionCeiling = COMPOSITION_WEIGHT * target.ranking.total

        private val found = mutableListOf<RoundResult>()
        var nodes = 0L
            private set

        /**
         * Best score first, and among equals the arrangement that costs the
         * player least: fewest donors stranded on an edge where they crossbreed
         * each other, then fewest plants overall.
         */
        fun results(): List<RoundResult> = found.sortedWith(
            compareByDescending<RoundResult> { it.score }
                .thenBy { it.crowded }
                .thenBy { it.donorTotal }
        )

        fun run() {
            descend(0, 0)
        }

        private fun worstKept(): Double =
            if (found.size < keep) Double.NEGATIVE_INFINITY else found.minOf { it.score }

        private fun descend(start: Int, used: Int) {
            nodes++
            if (nodes and CANCELLATION_CHECK_MASK == 0L) context.ensureActive()

            if (used > 0) record(used)
            if (used == rules.maxDonors) return
            // Cheapest prune first. `bound` is the one that tightens as results
            // accumulate, and it also scans fewer genes per candidate, so the
            // no-centre check only pays for itself on the nodes it survives.
            if (used > 0 && bound(start, used) <= worstKept()) return
            if (centre == null && !canStillSettleEverySlot(start, used)) return

            for (index in start until size) {
                val maxCopies = min(quantities[index], rules.maxDonors - used)
                if (maxCopies <= 0) continue
                for (copies in 1..maxCopies) {
                    addCopy(index)
                    chosen[index] = copies
                    descend(index + 1, used + copies)
                }
                repeat(maxCopies) { removeCopy(index) }
                chosen[index] = 0
            }
        }

        private fun addCopy(index: Int) {
            val row = genes[index]
            for (slot in 0 until Gene.SLOTS) {
                val gene = row[slot]
                tally[slot * GENE_COUNT + gene] += weight(gene)
            }
        }

        private fun removeCopy(index: Int) {
            val row = genes[index]
            for (slot in 0 until Gene.SLOTS) {
                val gene = row[slot]
                tally[slot * GENE_COUNT + gene] -= weight(gene)
            }
        }

        private fun weight(geneOrdinal: Int): Int =
            if (geneOrdinal < Gene.GREEN_COUNT) rules.greenWeight else rules.redWeight

        private fun record(used: Int) {
            val masks = IntArray(Gene.SLOTS) { keepingCentre(tally, it, centre) }
            // With no plant named for the middle, a slot the donors cannot
            // settle is unknown rather than kept — and an unknown slot scores
            // above a bad one, so it would otherwise beat honest arrangements
            // on nothing but its own vagueness.
            if (centre == null && masks.any { it == 0 }) return
            val score = scoreMasks(masks, target)
            if (score <= worstKept()) return

            // Pack the six 5-bit masks into a Long instead of building a string:
            // `record` runs on every improving node, and per-node allocation is
            // exactly what makes a branch & bound search slow.
            var signature = 0L
            for (slot in 0 until Gene.SLOTS) {
                signature = signature or (masks[slot].toLong() shl (slot * GENE_COUNT))
            }
            val existing = found.indexOfFirst { it.signature == signature }
            val result = RoundResult(
                signature = signature,
                score = score,
                donorCounts = chosen.copyOf(),
                donorTotal = used,
                outcome = PredictedGenome.fromMasks(masks),
            )
            if (existing >= 0) {
                // Same outcome from fewer plants is strictly better for the player.
                if (found[existing].donorTotal > used) found[existing] = result
                return
            }
            found += result
            if (found.size > keep) {
                found.removeAt(found.indices.minBy { found[it].score })
            }
        }

        /**
         * Whether any completion of the current donors could settle all six slots.
         *
         * Only the no-centre search asks. It needs this rather more than the
         * scoring bound does: [record] throws away anything with an unsettled
         * slot, so on a pool where nothing settles everything `found` stays
         * empty, `worstKept` stays at negative infinity, and [bound] never
         * prunes a thing — the search would walk every multiset in the pool for
         * want of a single result to compare against.
         *
         * The estimate is deliberately generous: it lets every remaining
         * candidate carrying a gene count towards that gene alone, ignoring the
         * other five slots those same plants would also fill. So a slot it
         * writes off is one no arrangement could have settled, and pruning there
         * loses nothing.
         */
        private fun canStillSettleEverySlot(start: Int, used: Int): Boolean {
            val room = rules.maxDonors - used
            for (slot in 0 until Gene.SLOTS) {
                val base = slot * GENE_COUNT
                var reachable = 0
                for (gene in 0 until GENE_COUNT) {
                    var available = 0
                    for (index in start until size) {
                        if (genes[index][slot] == gene) available += quantities[index]
                    }
                    val value = tally[base + gene] + weight(gene) * min(available, room)
                    if (value > reachable) reachable = value
                }
                if (reachable <= rules.highestBar) return false
            }
            return true
        }

        /**
         * Optimistic ceiling on any completion of the current partial donor set.
         *
         * Per slot, take the better of keeping the current resolution and any
         * green still reachable from the remaining candidates — relaxed by
         * ignoring the reds those candidates would also drag in, and by assuming
         * the composition term lands perfectly. Both relaxations only ever
         * inflate the estimate, which is what keeps the bound admissible: it can
         * never prune away a genuinely better branch.
         *
         * A slot with no middle plant and nothing settling it prices at
         * `VALUE_UNCHANGED`, above anything a completion could actually score
         * there — every completion either settles it, which [record] prices for
         * real, or is thrown away. So the no-centre search is bounded loosely
         * rather than wrongly.
         */
        private fun bound(start: Int, used: Int): Double {
            val room = rules.maxDonors - used
            var total = compositionCeiling

            for (slot in 0 until Gene.SLOTS) {
                val base = slot * GENE_COUNT
                val red = max(
                    tally[base + Gene.WATER.ordinal],
                    tally[base + Gene.EMPTY.ordinal],
                )
                var best = slotValue(keepingCentre(tally, slot, centre))

                for (gene in 0 until Gene.GREEN_COUNT) {
                    var available = 0
                    for (index in start until size) {
                        if (genes[index][slot] == gene) available += quantities[index]
                    }
                    val reachable = tally[base + gene] + rules.greenWeight * min(available, room)
                    // Clearing the middle plant's bar is now part of winning the
                    // slot, so a green that cannot clear it is not reachable.
                    if (reachable > red && reachable > bars[slot]) {
                        val candidate = GREEN_VALUES[gene]
                        if (candidate > best) best = candidate
                    }
                }
                total += best
            }
            return total
        }
    }

    private class RoundResult(
        val signature: Long,
        val score: Double,
        val donorCounts: IntArray,
        val donorTotal: Int,
        val outcome: PredictedGenome,
    ) {
        /** Donors this arrangement cannot keep clear of each other in the planter. */
        val crowded: Int
            get() = (donorTotal - GeneticsRules.NON_ADJACENT_DONORS).coerceAtLeast(0)
    }

    companion object {
        /**
         * How many branches may search at once.
         *
         * Deliberately below [DEFAULT_BEAM_WIDTH]. `RoundSearch.run()` is
         * ordinary recursion with no suspension point — `ensureActive()` throws,
         * it never yields — so a branch holds its worker thread from dispatch
         * until it finishes. Fanning all eight onto [Dispatchers.Default], whose
         * budget is `max(2, availableProcessors)`, takes every CPU permit on a
         * four- or eight-core phone. Nothing else dispatched there can start,
         * and that includes this very screen's clone flow, which maps under
         * `flowOn(Dispatchers.Default)` — so editing the pool mid-solve would
         * stop updating the list, and stop cancelling the now-stale solve, until
         * some branch happened to return.
         *
         * Four leaves headroom on the eight-core devices this targets while
         * still keeping the big cores busy. On a two-core device Default's
         * budget is already 2 and this cap does nothing; reading the real core
         * count would need an `expect val`, which is not worth it for that case.
         */
        private const val SEARCH_PARALLELISM = 4

        /**
         * Cached rather than built per solve: a fresh view each time would hand
         * every concurrent solve its own budget and undo the cap.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        private val searchDispatcher =
            Dispatchers.Default.limitedParallelism(SEARCH_PARALLELISM)

        private const val GENE_COUNT = 5

        /** Bits of [Gene.WATER] and [Gene.EMPTY] — the two non-beneficial genes. */
        private val RED_MASK = Gene.WATER.bit or Gene.EMPTY.bit

        /** `G` and `Y` — the two genes that change what a harvest is worth. */
        private const val VALUE_PAYOFF_GREEN = 1.0

        /**
         * `H`, in a slot the target did not ask for.
         *
         * Below [VALUE_PAYOFF_GREEN] because hardiness is not the same kind of
         * good gene. Growth and yield scale a plant's output without limit —
         * more of either is always more crop per hour — where hardiness only
         * softens environmental damage, and a plant that survives its biome
         * survives it no harder for carrying six copies instead of two. Six `H`
         * is a clone that grows slowly and gives little, and scoring it level
         * with `GGGGGG` is how it came to be reported as the best a library
         * could reach.
         *
         * Deliberately still positive: an `H` is a green, and a green slot is
         * always worth more than the `W` or `X` that would otherwise be sitting
         * there. This ranks the beneficial genes, it does not make one of them
         * bad.
         */
        private const val VALUE_SPARE_HARDINESS = 0.6

        private const val VALUE_UNCHANGED = 0.0
        private const val VALUE_MIXED_BAD = -3.0
        private const val VALUE_BAD = -5.0
        private const val AMBIGUITY_PENALTY = 0.4

        /**
         * What one gene of the requested composition is worth, on top of its
         * [GREEN_VALUES] entry.
         *
         * `2.5` rather than the `1.5` this used to be, because it absorbed the
         * `VALUE_DESIRED`/`VALUE_OTHER_GOOD` split that [slotValue] used to
         * apply per slot: a wanted gene scored `2.0 + 1.5` there and scores
         * `1.0 + 2.5` here. Identical for every copy inside the requested count,
         * which is what keeps this a fix to surplus rather than a re-tune — and
         * the ceiling the bound relaxes to (`COMPOSITION_WEIGHT * total` plus a
         * green in every slot) comes to the same 21 it always did.
         */
        private const val COMPOSITION_WEIGHT = 2.5

        /**
         * Per-slot value of each beneficial gene, indexed by [Gene] ordinal.
         *
         * Safe to index by ordinal: [Gene] documents the greens as occupying
         * `0 until GREEN_COUNT`, and the whole solver already relies on it.
         */
        private val GREEN_VALUES = doubleArrayOf(
            VALUE_PAYOFF_GREEN, // Gene.GROWTH
            VALUE_PAYOFF_GREEN, // Gene.YIELD
            VALUE_SPARE_HARDINESS, // Gene.HARDINESS
        )

        /** Check for cancellation every 4096 nodes. */
        private const val CANCELLATION_CHECK_MASK = 0xFFFL

        const val DEFAULT_MAX_GENERATIONS = 3
        const val DEFAULT_BEAM_WIDTH = 8

        /**
         * Arrangements handed to the valuation per pool.
         *
         * Wider than [DEFAULT_BEAM_WIDTH] because the beam ranks on a heuristic
         * that cannot see what a miss is worth, so the arrangement with the best
         * misses is often not the one with the best odds.
         */
        private const val ADAPTIVE_CANDIDATES = 16

        /**
         * Named plants tried in the middle per search, on top of "any plant".
         *
         * Every one is a full extra search, so this is a straight trade of time
         * against how good the middle plant gets. Four covers the clones whose
         * genes are actually worth defending.
         */
        private const val CENTRE_CANDIDATES = 4

        /**
         * Middles the valuation prices, out of `CENTRE_CANDIDATES + 1`.
         *
         * Two: "any plant" and the best-scoring clone. The valuation runs a
         * sub-search per kept miss, so each extra middle here multiplies the
         * most expensive part of a solve rather than adding to it. Those two are
         * the ones that answer different questions — one frees the whole library
         * to be donors, the other defends the genes already worth keeping — and
         * a third would mostly re-answer the second.
         */
        private const val ADAPTIVE_CENTRES = 2
    }
}
