package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PlantingOrder

/**
 * Works out the order to plant a round's donors so its ties land the right way.
 *
 * The rule being exploited is in [PlantingOrder]: the game keeps a running best
 * over its neighbours and replaces it only on a **strict** improvement, so two
 * genes that finish level are settled by which one got there first.
 *
 * ### Why this brute-forces rather than sorts
 *
 * The obvious heuristic — plants carrying wanted genes first — gets the common
 * cases and quietly loses the interesting ones, because a plant is rarely wanted
 * in every tied slot at once. It can be the one supplying the `G` slot 2 needs
 * *and* the one supplying the `W` slot 5 must be denied, and no single position
 * in the order serves both.
 *
 * A planter holds at most [GeneticsRules.MAX_SUPPORTED_DONORS] donors, so the
 * whole space is at most `8! = 40320` orders — and far fewer in practice, since
 * copies of one clone are interchangeable and only distinct arrangements are
 * walked. That is small enough to search exactly, which is worth doing because
 * the answer is advice a player follows literally.
 *
 * It stays off the hot path: this runs on the two or three steps of a finished
 * plan, never inside the solver's node loop.
 *
 * ### What an order is scored against
 *
 * An order is replayed across **all six slots** into the one genome the round
 * comes out at when the donors go in that order — a single-candidate slot is the
 * gene already settled there (a donor winner, or the kept centre gene), and a
 * tied slot is the running-max winner of the game's own walk. That genome is
 * then judged against the same reading the round's odds use, so the advice and
 * the quoted chance cannot disagree about what "on target" means:
 *
 * - On the round that **finishes** a plan the target is a composition, so
 *   `BreedingStep.successProbability` counts every on-target arrangement — and
 *   here an order lands when its genome satisfies the [GeneTarget], whichever
 *   arrangement of the composition it happens to be.
 * - On a round breeding a **donor** for the next one, slot order is everything,
 *   so the odds price one named genome — and here an order lands only when it
 *   reproduces `BreedingStep.result` exactly.
 *
 * The two are told apart by whether the aim (`BreedingStep.result`) satisfies
 * the target: the finishing round is aimed at a genome that does, the donor
 * round at `bestCase`, which by construction does not. So the target has to be a
 * parameter, which both call sites of `CrossbreedSolver.ordered` already have in
 * scope.
 *
 * This replaces an earlier gate that shipped only a **clean sweep** — every tied
 * slot landing on the named `result`. That was safe but conservative: an order
 * producing a different, equally valid arrangement of the same composition was
 * thrown away for not matching the named genome slot for slot. Replaying the
 * whole genome and asking the target, rather than counting tied slots against
 * one arrangement, is what closes that gap. It stays safe — an order whose
 * genome misses is carried with [PlantingOrder.landsOnPlan] `false` and never
 * shown — because a miss under this reading is a different certainty, not a
 * better gamble.
 */
class PlantingOrderPlanner(
    private val rules: GeneticsRules = GeneticsRules.Default,
) {

    /**
     * The order for [step] aimed at [target], or `null` when order cannot change
     * what the round makes.
     *
     * Null covers the cases where saying anything would be noise: a round with
     * one plant in it, a round that resolves every slot outright, and copies of
     * one clone that cannot be ordered against themselves. An order whose genome
     * misses the target is *not* null — it comes back with
     * [PlantingOrder.landsOnPlan] `false`, for tests and diagnostics, and the
     * caller keeps it off the screen through [PlantingOrder.isWorthShowing].
     */
    fun order(step: BreedingStep, target: GeneTarget): PlantingOrder? {
        val plants = step.donors.flatMap { placement ->
            List(placement.count) { placement.genome }
        }
        if (plants.size < 2) return null

        val tied = (0 until Gene.SLOTS).filter { step.outcome.slots[it].candidates.size > 1 }
        // Every slot already settled: order changes nothing, so there is no
        // order worth naming.
        if (tied.isEmpty()) return null

        // A slot no donor could take is one the middle plant keeps, and the step
        // does not carry which gene that is. Replaying it would invent one out of
        // the donors that just failed to win it, so there is nothing honest to
        // say about the round as a whole.
        if (step.outcome.hasUnchangedSlots) return null

        // The genome the round is planted for. Without one there is nothing to
        // judge a replayed genome against.
        val aim = step.result ?: return null

        val distinct = plants.distinctBy { it.symbols }
        // Copies of one clone are the same plant. Numbering four of them 1 to 4
        // would read as an instruction where there is no decision to make.
        if (distinct.size < 2) return null

        val remaining = IntArray(distinct.size) { index ->
            plants.count { it.symbols == distinct[index].symbols }
        }

        // The gene each slot already holds, or -1 when it is tied and the order
        // decides it. A single candidate is a donor winner or the centre's kept
        // gene either way, so it is fixed whatever the order.
        val fixed = IntArray(Gene.SLOTS) { slot ->
            val candidates = step.outcome.slots[slot].candidates
            if (candidates.size == 1) candidates[0].ordinal else -1
        }

        // Which reading the round's odds use, and so which this order is judged
        // by: the finishing round aims at a genome that satisfies the target,
        // the donor round at `bestCase`, which does not.
        val wholeComposition = target.isSatisfiedBy(aim)

        val search = Search(distinct, remaining, fixed, aim, target, wholeComposition, plants.size)
        search.run()

        val producedGenes = search.bestGenes ?: return null
        return PlantingOrder(
            plants = search.bestOrder!!.map { distinct[it] }.toImmutableList(),
            result = Genome(producedGenes.map { Gene.entries[it] }.toImmutableList()),
            landsOnPlan = search.bestLands,
            decisive = search.bestDecisive,
        )
    }

    /**
     * Depth-first walk over the distinct orders of the donor multiset.
     *
     * Written as a class rather than nested functions so the scratch tally and
     * the running best are fields: the walk touches them on every leaf, and a
     * closure capturing them boxes each one.
     */
    private inner class Search(
        private val distinct: List<Genome>,
        private val remaining: IntArray,
        /** Gene ordinal per slot, or -1 for a tied slot the order decides. */
        private val fixed: IntArray,
        private val aim: Genome,
        private val target: GeneTarget,
        /** True when the round is judged on the whole composition, not one genome. */
        private val wholeComposition: Boolean,
        private val total: Int,
    ) {
        private val order = IntArray(total)

        /** Reused across leaves; [replay] zeroes it per tied slot. */
        private val running = IntArray(GENE_COUNT)

        /** The genome the current order produces, filled per leaf by [replay]. */
        private val produced = IntArray(Gene.SLOTS)

        private val aimGenes = IntArray(Gene.SLOTS) { aim.genes[it].ordinal }

        private var explored = 0

        var bestOrder: IntArray? = null
            private set

        /** Produced genome of [bestOrder] as gene ordinals, or `null` before the walk. */
        var bestGenes: IntArray? = null
            private set

        var bestLands = false
            private set

        /** Plants of [bestOrder] the player has to obey — `PlantingOrder.decisive`. */
        var bestDecisive = 1
            private set

        /**
         * Lower is better. Summed position at which each tied slot's winner
         * reached its max — a gene that leads from the second plant has more
         * room than one that only edges ahead on the last, so among orders that
         * land equally the one that locks in earliest is the sturdier advice.
         */
        private var bestSettledAt = Int.MAX_VALUE

        fun run() {
            walk(0)
        }

        private fun walk(depth: Int) {
            if (explored >= MAX_ORDERS) return
            if (depth == total) {
                explored++
                val lands = replay()
                val settledAt = lastSettledAt
                // Landing beats missing; among equals, settling earliest wins,
                // and an exact tie keeps whichever order was walked first.
                val better = (lands && !bestLands) ||
                    (lands == bestLands && settledAt < bestSettledAt)
                if (better) {
                    bestLands = lands
                    bestSettledAt = settledAt
                    bestDecisive = lastDecisive
                    bestOrder = order.copyOf()
                    bestGenes = produced.copyOf()
                }
                return
            }
            for (index in distinct.indices) {
                if (remaining[index] == 0) continue
                remaining[index]--
                order[depth] = index
                walk(depth + 1)
                remaining[index]++
            }
        }

        /** Filled by [replay]: how late this order's tied slots settled, summed. */
        private var lastSettledAt = 0

        /**
         * Filled by [replay]: leading plants of this order that decide anything.
         *
         * One past the **latest** slot to settle, where [lastSettledAt] sums them.
         * The two answer different questions and the planner needs both: the sum
         * ranks orders against each other, and this is what the player is asked
         * to follow once one has been picked.
         */
        private var lastDecisive = 1

        /**
         * Replay [order] across all six slots into [produced] and report whether
         * that genome lands on plan.
         *
         * A fixed slot is copied straight through; a tied slot re-runs the game's
         * `GetDominantGeneWeighting` — a running weight per gene, a strict `>`,
         * the first gene to reach the top of the pile winning — and records how
         * far down the order that took.
         */
        private fun replay(): Boolean {
            var settledAt = 0
            var latest = 0
            for (slot in 0 until Gene.SLOTS) {
                val fixedGene = fixed[slot]
                if (fixedGene >= 0) {
                    produced[slot] = fixedGene
                    continue
                }
                running.fill(0)
                var bestValue = 0
                var winner = -1
                var winnerSettledAt = 0
                for (position in order.indices) {
                    val gene = distinct[order[position]].genes[slot]
                    val value = running[gene.ordinal] + rules.weightOf(gene)
                    running[gene.ordinal] = value
                    if (value > bestValue) {
                        bestValue = value
                        winner = gene.ordinal
                        winnerSettledAt = position
                    }
                }
                produced[slot] = winner
                settledAt += winnerSettledAt
                if (winnerSettledAt > latest) latest = winnerSettledAt
            }
            lastSettledAt = settledAt
            lastDecisive = latest + 1
            return landsOnPlan()
        }

        /**
         * Whether [produced] is a success under the round's own reading.
         *
         * The whole composition when the round finishes a plan — any arrangement
         * the target accepts — and the exact named genome when the round breeds a
         * donor for the next, where slot order is what the next round crosses.
         */
        private fun landsOnPlan(): Boolean {
            if (wholeComposition) {
                var growth = 0
                var yield = 0
                var hardiness = 0
                for (gene in produced) {
                    when (gene) {
                        Gene.GROWTH.ordinal -> growth++
                        Gene.YIELD.ordinal -> yield++
                        Gene.HARDINESS.ordinal -> hardiness++
                        // A `W`/`X` fails the target outright — the genome is not
                        // perfect, so no composition can satisfy it.
                        else -> return false
                    }
                }
                return growth >= target.growth &&
                    yield >= target.yield &&
                    hardiness >= target.hardiness
            }
            for (slot in 0 until Gene.SLOTS) {
                if (produced[slot] != aimGenes[slot]) return false
            }
            return true
        }
    }

    private companion object {
        private const val GENE_COUNT = 5

        /**
         * Orders walked before the search settles for the best it has found.
         *
         * `8! = 40320` is the whole space for a full planter of distinct donors,
         * so this only ever binds if [GeneticsRules.MAX_SUPPORTED_DONORS] grows.
         */
        private const val MAX_ORDERS = 40_320
    }
}
