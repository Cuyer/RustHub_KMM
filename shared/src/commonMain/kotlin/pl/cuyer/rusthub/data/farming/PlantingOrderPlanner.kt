package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.Gene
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
 * ### What the aim is, and why only a clean sweep ships
 *
 * The genes it steers towards are `BreedingStep.result` — one *named* genome,
 * where the target it came from is a composition. That is deliberate but it is
 * also why a partial order is not advice: settling some ties towards a named
 * arrangement makes the round deterministic on a genome the target may not
 * accept, where leaving it alone would have been a real chance at any
 * arrangement. `PlantingOrder.isWorthShowing` therefore requires
 * [PlantingOrder.settlesEverything], and a full sweep lands exactly on
 * `BreedingStep.result` — which satisfies the target whenever the round could.
 *
 * That makes the gate **safe but conservative**, and knowingly so. An order
 * settling slot 0 to `G` and slot 2 to `Y` where the aim reads `G..G` is thrown
 * away even when the genome it produces is a perfectly good arrangement of the
 * same composition. Closing that gap means scoring an order by whether the
 * genome it produces satisfies the `GeneTarget` — replaying all six slots rather
 * than the tied ones, and taking the target as a parameter, which both call
 * sites of `CrossbreedSolver.ordered` already have in scope. Worth doing; not
 * done here, because hiding a usable order costs the player nothing and showing
 * a harmful one costs them a round.
 */
class PlantingOrderPlanner(
    private val rules: GeneticsRules = GeneticsRules.Default,
) {

    /**
     * The order for [step], or `null` when order cannot change the outcome.
     *
     * Null covers the cases where saying anything would be noise: a round with
     * one plant in it, a round that resolves every slot outright, and a round
     * whose ties cannot go the plan's way whatever the order.
     */
    fun order(step: BreedingStep): PlantingOrder? {
        val plants = step.donors.flatMap { placement ->
            List(placement.count) { placement.genome }
        }
        if (plants.size < 2) return null

        val tied = (0 until Gene.SLOTS).filter { step.outcome.slots[it].candidates.size > 1 }
        if (tied.isEmpty()) return null

        // The genome the round is planted for. Without one there is nothing to
        // prefer at a tied slot, so there is no order worth naming.
        val aim = step.result ?: return null

        // A tie the plan does not want to win either way — the aimed gene is not
        // even among the candidates — is counted as a tie but can never be
        // settled, so it is left out of the search and reported honestly.
        val winnable = tied.filter { slot -> aim.genes[slot] in step.outcome.slots[slot].candidates }
        if (winnable.isEmpty()) {
            return null
        }

        val distinct = plants.distinctBy { it.symbols }
        // Copies of one clone are the same plant. Numbering four of them 1 to 4
        // would read as an instruction where there is no decision to make.
        if (distinct.size < 2) return null

        val remaining = IntArray(distinct.size) { index ->
            plants.count { it.symbols == distinct[index].symbols }
        }

        val search = Search(distinct, remaining, winnable, aim, plants.size)
        search.run()

        val best = search.bestOrder ?: return null
        if (search.bestScore <= 0) return null

        return PlantingOrder(
            plants = best.map { distinct[it] }.toImmutableList(),
            decidedSlots = search.bestScore,
            tiedSlots = tied.size,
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
        private val winnable: List<Int>,
        private val aim: Genome,
        private val total: Int,
    ) {
        private val order = IntArray(total)

        /** Reused across leaves; [score] zeroes it per slot rather than reallocating. */
        private val running = IntArray(GENE_COUNT)

        private var explored = 0

        var bestOrder: IntArray? = null
            private set
        var bestScore = -1
            private set

        /** Lower is better; only compared between orders settling the same count. */
        private var bestSettledAt = Int.MAX_VALUE

        fun run() {
            walk(0)
        }

        private fun walk(depth: Int) {
            if (explored >= MAX_ORDERS) return
            if (depth == total) {
                explored++
                val settled = score()
                if (settled > bestScore ||
                    (settled == bestScore && settledAt < bestSettledAt)
                ) {
                    bestScore = settled
                    bestSettledAt = settledAt
                    bestOrder = order.copyOf()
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

        /** Filled by [score]: how late the settled slots were settled, summed. */
        private var settledAt = 0

        /**
         * How many winnable ties [order] settles, replaying the game's own walk.
         *
         * Also records how far down the order each win landed. Two orders that
         * settle the same slots are not equally good advice: a gene that takes
         * the lead on the second plant and is never caught is a wider margin
         * than one that only edges ahead on the last, and this is a reading of
         * the game rather than a guarantee from it — so the order with the room
         * to spare is the one to hand the player.
         */
        private fun score(): Int {
            var count = 0
            settledAt = 0
            for (slot in winnable) {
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
                if (winner == aim.genes[slot].ordinal) {
                    count++
                    settledAt += winnerSettledAt
                }
            }
            return count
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
