package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ensureActive
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.CloneSource
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome
import kotlin.coroutines.CoroutineContext

/**
 * One arrangement of donors and what it resolves to.
 *
 * [donorCounts] indexes the pool it came from, matching `RoundSearch`'s output
 * so a chosen arrangement can be turned back into a [BreedingStep].
 */
internal class Arrangement(
    val donorCounts: IntArray,
    val donorTotal: Int,
    val outcome: PredictedGenome,
    /**
     * The plant in the middle this outcome was resolved against, or `null` when
     * the donors settle every slot and any plant will do.
     */
    val centre: Genome?,
    /**
     * The same donors as [donorCounts], resolved against the pool they index.
     *
     * Carried rather than rebuilt because the walk-order distribution needs the
     * genomes and their copy counts, and the valuation asks for it once per
     * arrangement per node.
     */
    val donors: List<DonorPlacement>,
)

/** One round of a plan: what to plant, and what to carry out of it. */
internal class AdaptiveStep(
    val arrangement: Arrangement,
    val pool: List<CloneEntry>,
    /** The genome this round is planted for — the target when it can finish. */
    val result: Genome,
    /** Chance one planting produces something worth keeping, the target included. */
    val keepProbability: Double,
)

/**
 * How many 20-minute rounds a pool really needs.
 *
 * ### What the old cost model was missing
 *
 * `expectedRounds` used to be `Σ 1/P(step)` — the cost of planting one
 * arrangement over and over until it rolls what you wanted, **throwing away
 * every other roll**. That is not what happens. A planting that misses still
 * leaves a plant in the ground, and that plant is a clone you now own and can
 * breed from. The pool grows every round, hit or miss.
 *
 * Costing that honestly makes each round a decision — plant, look at what came
 * out, keep it or replant — which is an optimal stopping problem:
 *
 * ```
 *     V(S) = 0 when S already holds a genome on target
 *     V(S) = min over arrangements A of
 *                (1 + Σ_{r kept} P(r)·V(S + r)) / P(keep anything)
 * ```
 *
 * The keep-set is chosen, not given: a miss is worth keeping only when carrying
 * it forward beats replanting. Because the set minimising `W` is a lower set in
 * `V`, sorting the misses by their continuation and scanning prefixes finds it
 * exactly, with no subset search.
 *
 * On the pool that exposed this the difference is 36.45 rounds against 7.24 —
 * twelve hours against two and a half. It also *changes the answer*: the
 * three-donor round that wins on `1/P` loses on `V`, because its misses are
 * worth less than the two-donor round's.
 *
 * ### Why it can only help
 *
 * `V` starts at the old number — one arrangement, replanted forever — and is
 * only ever lowered by pricing what the misses are worth. Every shortcut here
 * (depth limit, roll cap, priced-miss cap, node budget) removes options, so each
 * can only push `V` back towards that starting point. A run that spends its
 * budget degrades to exactly what shipped before, never to something worse.
 */
internal class AdaptiveRounds(
    private val target: GeneTarget,
    private val arrangementsOf: (List<CloneEntry>) -> List<Arrangement>,
    private val depth: Int = DEFAULT_DEPTH,
    private val nodeBudget: Long = DEFAULT_NODE_BUDGET,
) {

    private val memo = HashMap<String, Double>()
    private var nodes = 0L

    /**
     * What a round can really produce. The valuation is only as honest as the
     * odds it prices against, and reading them slot by slot let it cost an
     * arrangement at 23% that cannot reach the target at all — see
     * [WalkOrderOutcomes].
     */
    private val walkOrders = WalkOrderOutcomes()

    /** True once the search stopped exploring and fell back on the old number. */
    var exhausted: Boolean = false
        private set

    /**
     * The rounds this pool needs, and the line to walk to get there.
     *
     * The line is the principal variation: each round is the arrangement `V`
     * chose, followed by the roll it is really being planted for. A plan whose
     * rounds are all certainties reproduces exactly the fixed multi-step route
     * the search used to emit. Where the future genuinely turns on a roll, the
     * line stops rather than pretending to know which one you got.
     */
    fun plan(
        pool: List<CloneEntry>,
        context: CoroutineContext,
    ): Pair<Double, List<AdaptiveStep>>? {
        val rounds = decide(pool, depth, context).rounds
        if (!rounds.isFinite()) return null

        val line = mutableListOf<AdaptiveStep>()
        var current = pool
        var left = depth
        while (line.size < MAX_LINE) {
            if (current.any { target.isSatisfiedBy(it.genome) }) break
            val decision = decide(current, left, context)
            val arrangement = decision.arrangement ?: break
            val aim = decision.aim ?: break
            line += AdaptiveStep(
                arrangement = arrangement,
                pool = current,
                result = aim,
                keepProbability = decision.keepProbability,
            )
            if (target.isSatisfiedBy(aim)) break
            current = current + kept(aim)
            if (left > 1) left--
        }
        return if (line.isEmpty()) null else rounds to line
    }

    // ------------------------------------------------------------ the value

    private class Decision(
        val rounds: Double,
        val arrangement: Arrangement?,
        val keepProbability: Double,
        val aim: Genome?,
    )

    private fun decide(
        pool: List<CloneEntry>,
        left: Int,
        context: CoroutineContext,
    ): Decision {
        if (pool.any { target.isSatisfiedBy(it.genome) }) {
            return Decision(0.0, null, 1.0, null)
        }

        var best = Decision(Double.POSITIVE_INFINITY, null, 0.0, null)
        arrangementsOf(pool).forEach { arrangement ->
            context.ensureActive()
            val decision = evaluate(arrangement, pool, left, context)
            if (decision.betterThan(best)) best = decision
        }
        return best
    }

    /**
     * Fewer rounds first, then the arrangement that costs the player least.
     *
     * The second half matters as much as it did before the valuation existed:
     * only four donors fit in a planter without touching, so a fifth is a plant
     * that does not come back. Two arrangements that take the same time are not
     * equally cheap.
     */
    private fun Decision.betterThan(other: Decision): Boolean {
        if (rounds != other.rounds) return rounds < other.rounds
        val mine = arrangement ?: return false
        val theirs = other.arrangement ?: return true
        val crowding = mine.crowded() - theirs.crowded()
        if (crowding != 0) return crowding < 0
        return mine.donorTotal < theirs.donorTotal
    }

    private fun Arrangement.crowded(): Int =
        (donorTotal - GeneticsRules.NON_ADJACENT_DONORS).coerceAtLeast(0)

    private fun value(pool: List<CloneEntry>, left: Int, context: CoroutineContext): Double {
        if (pool.any { target.isSatisfiedBy(it.genome) }) return 0.0
        val key = signature(pool, left)
        memo[key]?.let { return it }
        val rounds = decide(pool, left, context).rounds
        memo[key] = rounds
        return rounds
    }

    /**
     * `(1 + Σ P·V) / P(keep)` for one arrangement, over the best keep-set.
     *
     * Rolls that land on target are counted as a block rather than enumerated —
     * every one of them continues at zero, so only their total share matters.
     */
    private fun evaluate(
        arrangement: Arrangement,
        pool: List<CloneEntry>,
        left: Int,
        context: CoroutineContext,
    ): Decision {
        val outcome = arrangement.outcome
        val outcomes = walkOrders.of(arrangement.donors, outcome)

        val onTarget: Double
        var aim: Genome?
        if (outcomes != null) {
            onTarget = outcomes.chanceOf { target.isSatisfiedBy(it) }
            aim = outcomes.likeliest { target.isSatisfiedBy(it) }
        } else {
            val match = outcome.matching(target)
            onTarget = match?.probability ?: 0.0
            aim = match?.genome
        }

        // Keep only what finishes, replant everything else: the old number, and
        // the bar every kept miss has to beat.
        var best = if (onTarget > 0.0) 1.0 / onTarget else Double.POSITIVE_INFINITY
        var keepProbability = onTarget

        val misses = missesWorthPricing(outcomes, outcome, pool)
        if (left > 1 && misses.isNotEmpty() && !budgetSpent()) {
            val priced = misses
                .map { (miss, chance) ->
                    context.ensureActive()
                    nodes++
                    Triple(miss, chance, value(pool + kept(miss), left - 1, context))
                }
                .filter { it.third.isFinite() }
                .sortedBy { it.third }

            var accProbability = onTarget
            var accCost = 0.0
            priced.forEach { (_, chance, carried) ->
                accProbability += chance
                accCost += chance * carried
                val rounds = (1.0 + accCost) / accProbability
                if (rounds < best) {
                    best = rounds
                    keepProbability = accProbability
                    // The round is planted for the best thing it can produce:
                    // the target if it can finish, else the miss worth most.
                    if (aim == null) aim = priced.first().first
                }
            }
        }

        return Decision(best, arrangement, keepProbability.coerceAtMost(1.0), aim)
    }

    /**
     * Misses worth carrying, with the share of plantings that produce each.
     *
     * Off the walk-order distribution when there is one, which is what stops the
     * valuation buying a continuation from a genome the round cannot roll. Every
     * miss then carries its own chance rather than an equal slice of the roll
     * space, because correlated slots do not make the reachable genomes equally
     * likely — two clones that finish level split 50/50 whatever their genes.
     *
     * Rolls carrying a `W` or an `X` are skipped outright: the target is
     * all-green, so such a roll can never satisfy it and is never what anyone
     * carries forward. That prune is exact for the branch, not a guess.
     */
    private fun missesWorthPricing(
        outcomes: RoundOutcomes?,
        outcome: PredictedGenome,
        pool: List<CloneEntry>,
    ): List<Pair<Genome, Double>> {
        val held = pool.mapTo(HashSet()) { it.genome.symbols }
        if (outcomes != null) {
            return outcomes.chances
                .filter { (genome, _) ->
                    genome.isPerfect &&
                        genome.symbols !in held &&
                        !target.isSatisfiedBy(genome)
                }
                .map { (genome, chance) -> genome to chance }
                .sortedByDescending { shortfall(it.first) }
                .take(MAX_MISSES_PRICED)
        }
        // No distribution: fall back to the roll space, capped as it always was
        // because that enumeration is the one that grows as `5^6`.
        val rolls = rollCount(outcome)
        if (rolls !in 1..MAX_ROLLS) return emptyList()
        val each = 1.0 / rolls.toDouble()
        return candidateMisses(outcome, held).map { it to each }
    }

    /**
     * Misses worth pricing under the slot-by-slot reading, most promising first
     * and capped.
     *
     * Only reached when there is no walk-order distribution to read — see
     * [missesWorthPricing]. Pricing one costs a whole sub-search, so misses that
     * could not plausibly be worth carrying are dropped rather than valued.
     * Dropping a roll is the same as refusing to keep it, which can only raise
     * `V` — the cap costs accuracy, never soundness.
     */
    private fun candidateMisses(outcome: PredictedGenome, held: Set<String>): List<Genome> {
        val found = mutableListOf<Genome>()

        fun walk(slot: Int, genes: List<Gene>) {
            if (found.size >= MAX_MISSES_SCANNED) return
            if (slot == Gene.SLOTS) {
                val genome = Genome(genes.toImmutableList())
                if (genome.symbols !in held && !target.isSatisfiedBy(genome)) found += genome
                return
            }
            outcome.slots[slot].candidates.forEach { gene ->
                if (gene.isBeneficial) walk(slot + 1, genes + gene)
            }
        }

        walk(0, emptyList())
        return found.sortedByDescending { shortfall(it) }.take(MAX_MISSES_PRICED)
    }

    /**
     * How close a genome sits to the target's composition; only shortfall counts.
     *
     * Ranked rather than literal, so that an unconstrained target — against
     * which every genome is short of nothing, and this orders the candidates
     * arbitrarily — still puts the balanced misses first. See
     * [GeneTarget.ranking].
     */
    private fun shortfall(genome: Genome): Int {
        val counts = genome.composition
        val ranking = target.ranking
        var missing = 0
        Gene.beneficial.forEach { gene ->
            val wanted = ranking.countOf(gene)
            if (wanted > 0) missing += maxOf(0, wanted - counts[gene.ordinal])
        }
        return -missing
    }

    // ------------------------------------------------------------- plumbing

    private fun budgetSpent(): Boolean {
        if (nodes >= nodeBudget) {
            exhausted = true
            return true
        }
        return false
    }

    /** Distinct rolls this outcome can produce, or 0 when a slot did not resolve. */
    private fun rollCount(outcome: PredictedGenome): Long {
        var total = 1L
        outcome.slots.forEach { slot ->
            if (slot.isUnchanged) return 0L
            total *= slot.candidates.size
        }
        return total
    }

    private fun kept(genome: Genome) = CloneEntry(
        id = "kept-${genome.symbols}",
        genome = genome,
        quantity = CloneEntry.MAX_QUANTITY,
        source = CloneSource.BRED,
    )

    private fun signature(pool: List<CloneEntry>, left: Int): String =
        pool.map { it.genome.symbols }.sorted().joinToString(",", postfix = "@$left")

    companion object {
        /**
         * How many acquisitions deep to look.
         *
         * Two is the practical ceiling and carries most of the win: never
         * keeping a miss against keeping one is 36 rounds against 7, where a
         * third level moves it far less for a great deal more work.
         */
        const val DEFAULT_DEPTH = 2

        /**
         * Priced misses allowed across a whole valuation.
         *
         * Each one is a fresh search over the pool plus that clone, so this is
         * the knob that decides how long a solve takes. Sixteen arrangements at
         * up to twenty-four misses apiece is 384 before the memo dedupes any,
         * so this leaves headroom for a second level without letting a large
         * library turn one solve into thousands of searches.
         */
        const val DEFAULT_NODE_BUDGET = 512L

        /** Arrangements with more possible rolls than this are not priced. */
        private const val MAX_ROLLS = 4096L

        /** Rolls collected per arrangement before the promising ones are chosen. */
        private const val MAX_MISSES_SCANNED = 4096

        /** Misses actually priced, each of which costs a sub-search. */
        private const val MAX_MISSES_PRICED = 24

        /** Rounds shown before the line stops guessing which roll you got. */
        private const val MAX_LINE = 3
    }
}
