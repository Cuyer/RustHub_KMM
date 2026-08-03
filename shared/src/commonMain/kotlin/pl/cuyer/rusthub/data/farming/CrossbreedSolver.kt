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

    /**
     * Resolve one crossbreed round from a concrete list of donor plants.
     *
     * Exposed on its own because it is the rule the whole feature rests on, and
     * because it is what unit tests pin against the documented behaviours.
     */
    fun crossbreed(donors: List<Genome>, centre: Genome): PredictedGenome {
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
     * One slot, with the middle plant holding it unless the donors take it.
     *
     * A slot the donors cannot take is not a `?` — the plant in the middle is
     * chosen, so what it keeps there is known.
     */
    private fun keepingCentre(tally: IntArray, slot: Int, centre: Genome): Int {
        val gene = centre.genes[slot]
        val taken = resolve(tally, slot * GENE_COUNT, rules.barFor(gene))
        return if (taken == 0) gene.bit else taken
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
        distinctPool.firstOrNull { target.isSatisfiedBy(it.genome) }?.let { existing ->
            return@withContext BreedingPlan(
                id = planId(target, emptyList()),
                target = target,
                steps = emptyList<BreedingStep>().toImmutableList(),
                finalGenome = existing.genome,
                finalOutcome = certainOutcome(existing.genome),
                reachesTarget = true,
                score = scoreOf(existing.genome, target),
            )
        }

        // Cost the plan by what its misses are worth, not by replanting one
        // arrangement and binning everything else — see [AdaptiveRounds]. The
        // valuation is bounded from above by the old number and returns null
        // rather than a guess when it cannot finish, so the search below stays
        // the answer for everything it does not improve.
        AdaptiveRounds(
            target = target,
            arrangementsOf = { candidates -> arrangementsFor(candidates, target, context) },
        ).plan(distinctPool, context)?.let { (rounds, line) ->
            adaptivePlan(target, rounds, line)?.let { plan -> return@withContext plan }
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
            // different search rather than another node inside one.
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
                    if (best == null || candidate.isBetterThan(best, target)) {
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
                return@withContext reached.toPlan(target)
            }

            if (nextBranches.isEmpty()) break
            branches = nextBranches
                .distinctBy { it.finalGenome()?.symbols }
                .sortedByDescending { scoreOf(it.finalGenome(), target) }
                .take(beamWidth)
        }

        // Nothing reachable beats what the player already holds, so every step
        // found is a 20-minute round that ends where it started. Report the
        // genome instead of a plan for breeding a duplicate.
        val bestBranch = best
        val owned = distinctPool.map { it.genome.symbols }.toSet()
        val outcome = bestBranch?.finalGenome()
        if (bestBranch == null || outcome == null || outcome.symbols in owned) {
            val bestOwned = distinctPool.maxByOrNull { scoreOf(it.genome, target) }?.genome
                ?: return@withContext null
            return@withContext BreedingPlan(
                id = planId(target, emptyList()),
                target = target,
                steps = emptyList<BreedingStep>().toImmutableList(),
                finalGenome = bestOwned,
                finalOutcome = certainOutcome(bestOwned),
                reachesTarget = target.isSatisfiedBy(bestOwned),
                score = scoreOf(bestOwned, target),
            )
        }

        bestBranch.toPlan(target)
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Candidate arrangements for one pool, for the valuation to price.
     *
     * The same beam the plan search uses, only wider: the valuation compares
     * arrangements on what their misses are worth, which the beam's heuristic
     * score does not know about, so it is given more of them to choose from.
     */
    /**
     * Plants worth putting in the middle.
     *
     * The middle plant is a real choice: it sets the bar in every slot and keeps
     * whatever the donors cannot take off it. Trying every clone would multiply
     * the search by the size of the library, so this takes the few whose genes
     * are worth keeping — the ones that already serve the target best.
     */
    private fun centresFor(pool: List<CloneEntry>, target: GeneTarget): List<Genome> =
        pool.map { it.genome }
            .sortedByDescending { scoreOf(it, target) }
            .take(CENTRE_CANDIDATES)

    private fun arrangementsFor(
        pool: List<CloneEntry>,
        target: GeneTarget,
        context: CoroutineContext,
    ): List<Arrangement> {
        // One middle plant for the valuation, rather than the four the plan
        // search tries: the valuation already prices a sub-search per kept miss,
        // and multiplying that by the middle-plant choice too is not affordable.
        val centre = centresFor(pool, target).first()
        return RoundSearch(pool, target, ADAPTIVE_CANDIDATES, context, centre)
            .apply { run() }
            .results()
            .map { result ->
                Arrangement(
                    donorCounts = result.donorCounts,
                    donorTotal = result.donorTotal,
                    outcome = result.outcome,
                    centre = centre,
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
        val steps = line.mapIndexed { index, step ->
            buildStep(
                index = index,
                pool = step.pool,
                donorCounts = step.arrangement.donorCounts,
                outcome = step.arrangement.outcome,
                target = target,
                centre = step.arrangement.centre,
            )
        }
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
     * Assemble one round from the donors the search settled on.
     *
     * There is no centre plant to choose. The receiving plant contributes
     * nothing to the tally — the reference implementation crossbreeds from the
     * donors alone — and every donor puts its whole weight on one gene per slot,
     * so with at least one donor some gene in every slot always reaches the
     * threshold. A slot can therefore never go unresolved, and whatever sits in
     * the middle keeps none of its own genes.
     */
    private fun buildStep(
        index: Int,
        pool: List<CloneEntry>,
        donorCounts: IntArray,
        outcome: PredictedGenome,
        target: GeneTarget,
        centre: Genome,
    ): BreedingStep {
        // `mapIndexedNotNull` is not generated for primitive arrays, so build the
        // list explicitly rather than boxing the whole thing just to filter it.
        val donors = buildList {
            donorCounts.forEachIndexed { poolIndex, count ->
                if (count > 0) add(DonorPlacement(pool[poolIndex].genome, count))
            }
        }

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
        val match = outcome.matching(target)

        return BreedingStep(
            index = index,
            donors = donors.toImmutableList(),
            outcome = outcome,
            result = match?.genome ?: outcome.bestCase(),
            successProbability = match?.probability ?: outcome.successProbability,
            centre = centre,
        )
    }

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
         * is what determines how long the player waits — and only then fewer
         * donors left crowded.
         *
         * Crowding ranks below waiting time on purpose: a donor lost to an edge
         * costs one plant, where an extra expected round costs twenty minutes.
         * It ranks above nothing at all, though, because two plans that take the
         * same time are not equally cheap if one of them eats its own donors.
         */
        fun isBetterThan(other: Branch?, target: GeneTarget): Boolean {
            if (other == null) return true
            val mine = scoreOf(finalGenome(), target)
            val theirs = scoreOf(other.finalGenome(), target)
            if (mine != theirs) return mine > theirs
            if (expectedRounds() != other.expectedRounds()) {
                return expectedRounds() < other.expectedRounds()
            }
            return crowdedDonors() < other.crowdedDonors()
        }

        fun expectedRounds(): Double = steps.sumOf { it.expectedAttempts }

        fun crowdedDonors(): Int = steps.sumOf { it.crowdedDonors }

        fun toPlan(target: GeneTarget): BreedingPlan {
            val genome = finalGenome()
            return BreedingPlan(
                id = planId(target, steps),
                target = target,
                steps = steps.toImmutableList(),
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
            value += slotValue(mask, target)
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
        var shortfall = 0.0
        for (gene in 0 until Gene.GREEN_COUNT) {
            val wanted = target.countOf(Gene.entries[gene])
            if (wanted > 0) shortfall += max(0.0, wanted - greenCounts[gene])
        }
        return value + COMPOSITION_WEIGHT * (target.total - shortfall)
    }

    private fun slotValue(mask: Int, target: GeneTarget): Double {
        if (mask == 0) return VALUE_UNCHANGED
        val bits = countBits(mask)
        if (mask and RED_MASK != 0) {
            return if (bits == 1) VALUE_BAD else VALUE_MIXED_BAD
        }
        var sum = 0.0
        for (gene in 0 until Gene.GREEN_COUNT) {
            if (mask and (1 shl gene) != 0) {
                sum += if (target.isDesired(Gene.entries[gene])) VALUE_DESIRED else VALUE_OTHER_GOOD
            }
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
         */
        private val centre: Genome,
    ) {
        private val size = pool.size

        private val bars = IntArray(Gene.SLOTS) { rules.barFor(centre.genes[it]) }

        /** `[candidate][slot]` → gene ordinal. Flat arrays keep the hot loop tight. */
        private val genes = Array(size) { index ->
            IntArray(Gene.SLOTS) { slot -> pool[index].genome.genes[slot].ordinal }
        }
        private val quantities = IntArray(size) { min(pool[it].quantity, rules.maxDonors) }
        private val tally = IntArray(Gene.SLOTS * GENE_COUNT)
        private val chosen = IntArray(size)
        private val compositionCeiling = COMPOSITION_WEIGHT * target.total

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
            if (used > 0 && bound(start, used) <= worstKept()) return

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
         * Optimistic ceiling on any completion of the current partial donor set.
         *
         * Per slot, take the better of keeping the current resolution and any
         * green still reachable from the remaining candidates — relaxed by
         * ignoring the reds those candidates would also drag in, and by assuming
         * the composition term lands perfectly. Both relaxations only ever
         * inflate the estimate, which is what keeps the bound admissible: it can
         * never prune away a genuinely better branch.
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
                var best = slotValue(keepingCentre(tally, slot, centre), target)

                for (gene in 0 until Gene.GREEN_COUNT) {
                    var available = 0
                    for (index in start until size) {
                        if (genes[index][slot] == gene) available += quantities[index]
                    }
                    val reachable = tally[base + gene] + rules.greenWeight * min(available, room)
                    // Clearing the middle plant's bar is now part of winning the
                    // slot, so a green that cannot clear it is not reachable.
                    if (reachable > red && reachable > bars[slot]) {
                        val candidate = if (target.isDesired(Gene.entries[gene])) {
                            VALUE_DESIRED
                        } else {
                            VALUE_OTHER_GOOD
                        }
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

        private const val VALUE_DESIRED = 2.0
        private const val VALUE_OTHER_GOOD = 1.0
        private const val VALUE_UNCHANGED = 0.0
        private const val VALUE_MIXED_BAD = -3.0
        private const val VALUE_BAD = -5.0
        private const val AMBIGUITY_PENALTY = 0.4
        private const val COMPOSITION_WEIGHT = 1.5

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
         * Plants tried in the middle per search.
         *
         * Every one is a full extra search, so this is a straight trade of time
         * against how good the middle plant gets. Four covers the clones whose
         * genes are actually worth defending.
         */
        private const val CENTRE_CANDIDATES = 4
    }
}
