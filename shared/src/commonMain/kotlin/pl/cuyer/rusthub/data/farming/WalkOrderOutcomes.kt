package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.data.farming.WalkOrderOutcomes.Companion.MAX_CLASSES
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome

/**
 * The genomes one round can actually come out at, and how often.
 *
 * [chances] sums to 1 and never holds a genome the round cannot produce, which
 * is the whole difference from reading probabilities off [PredictedGenome] slot
 * by slot.
 */
internal class RoundOutcomes(val chances: Map<Genome, Double>) {

    /** Total chance the round produces a genome [accept] is happy with. */
    fun chanceOf(accept: (Genome) -> Boolean): Double {
        var total = 0.0
        for ((genome, chance) in chances) {
            if (accept(genome)) total += chance
        }
        return total
    }

    /**
     * The likeliest genome [accept] is happy with, or `null` when there is none.
     *
     * Ties go to whichever genome sorts first rather than to whichever the
     * enumeration happened to reach: the walk visits donors in the order the
     * arrangement listed them, which is stable within a run but not something
     * worth resting "the same pool always plans the same way" on.
     */
    fun likeliest(accept: (Genome) -> Boolean): Genome? {
        var best: Genome? = null
        var bestChance = 0.0
        for ((genome, chance) in chances) {
            if (!accept(genome)) continue
            val current = best
            val better = current == null || chance > bestChance ||
                (chance == bestChance && genome.symbols < current.symbols)
            if (better) {
                best = genome
                bestChance = chance
            }
        }
        return best
    }
}

/**
 * What a round comes out at, costed over **walk orders** rather than per slot.
 *
 * ### The bug this exists to fix
 *
 * `PredictedGenome.successProbability` multiplies the six slots together, as if
 * each rolled on its own. The game does not do that. `GrowableGenetics` builds
 * the neighbour list **once** and hands that same list to
 * `GetDominantGeneWeighting` for every slot `i`:
 *
 * ```csharp
 * List<GrowableGene> list = ...;                       // built once
 * for (int i = 0; i < growable.Genes.Genes.Length; i++)
 *     GeneWeighting w = GetDominantGeneWeighting(growable, list, i);
 * ```
 *
 * So all six slots are decided by one ordering and they are perfectly
 * correlated. Two `GGGGGG` and two `YYYYYY` do not roll `[GY]` six times
 * independently — the round comes out `GGGGGG` or `YYYYYY` and nothing else, so
 * a target of four growth and two yield is not the 23% gamble the slot-by-slot
 * reading quotes, it is impossible. The planner then costs an hour of the
 * player's time against that number.
 *
 * This does not settle *what* fixes the walk order — see `PlantingOrder`, where
 * the app deliberately declines to claim that planting time drives it. It fixes
 * only what the six slots have in common, which the decompiled code does hand
 * us. If planting order turns out to be the lever the player beats these odds by
 * following the badges; if it does not, these are the odds.
 *
 * ### Why this is cheap enough to run inside the search
 *
 * Enumerating `8!` orderings per arrangement would be ruinous. Two exact
 * reductions make it affordable, and both are pinned against a brute-force walk
 * over every permutation in `WalkOrderOutcomesTest`:
 *
 * 1. **Only the last copy of each donor matters.** A gene reaches its final
 *    tally at the position of the last plant carrying it, and a tie goes to
 *    whichever gene got there first — so the round depends on the order the
 *    *distinct* donors finish in, not on where their earlier copies sat. Eight
 *    plants drawn from three clones is `3!` orderings, not `8!`.
 * 2. **Donors carrying no contested gene drop out.** A clone holding the losing
 *    gene in every tied slot cannot change any of them, so it leaves the
 *    enumeration entirely — denominators included, which stays exact because
 *    deleting a class from the "who finishes last" draw leaves the remaining
 *    classes' relative order untouched.
 *
 * Each finishing order is weighted by how often a shuffle produces it: the last
 * plant in the ground belongs to a clone in proportion to how many copies of it
 * went in, and the rest follows by the same draw over what is left. That is
 * where a two-copy clone getting the last word more often than a one-copy clone
 * comes from, and it is why the weights are not simply `1/n!`.
 */
internal class WalkOrderOutcomes {

    /**
     * The distribution for [donors] resolving into [outcome], or `null` when
     * this cannot answer.
     *
     * Null covers a slot no donor settled — the middle plant keeps it and the
     * outcome does not record which gene that is — and an arrangement with more
     * contested donors than [MAX_CLASSES]. Callers keep the slot-by-slot reading
     * there, which is what shipped before this existed.
     */
    fun of(donors: List<DonorPlacement>, outcome: PredictedGenome): RoundOutcomes? {
        if (outcome.hasUnchangedSlots || donors.isEmpty()) return null

        val fixed = IntArray(Gene.SLOTS) { slot ->
            val candidates = outcome.slots[slot].candidates
            if (candidates.size == 1) candidates[0].ordinal else -1
        }
        val tied = (0 until Gene.SLOTS).filter { fixed[it] < 0 }
        if (tied.isEmpty()) {
            val settled = Genome(fixed.map { Gene.entries[it] }.toImmutableList())
            return RoundOutcomes(mapOf(settled to 1.0))
        }

        // A donor only matters if it carries a gene still in contention
        // somewhere. One holding the loser in every tied slot adds weight that
        // never wins, so where it lands in the order changes nothing at all.
        val contested = donors.filter { donor ->
            tied.any { slot -> donor.genome.genes[slot] in outcome.slots[slot].candidates }
        }
        // Under two there is nothing to order, and every candidate of a tied
        // slot is carried by some donor, so this only trips on a malformed
        // outcome rather than on a real arrangement.
        if (contested.size < 2 || contested.size > MAX_CLASSES) return null

        return Walk(contested, outcome, fixed, tied).run()
    }

    /**
     * Depth-first walk over which donor finishes last, then next-to-last, and so
     * on — the only thing about an ordering that changes the round.
     *
     * A class rather than nested functions for the same reason
     * `PlantingOrderPlanner.Search` is one: the rank scratch and the tally are
     * touched on every leaf, and a closure capturing them boxes each one.
     */
    private class Walk(
        private val donors: List<DonorPlacement>,
        outcome: PredictedGenome,
        fixed: IntArray,
        private val tied: List<Int>,
    ) {
        private val size = donors.size

        /** Finishing rank per donor: 0 finished first, `size - 1` finished last. */
        private val ranks = IntArray(size)

        /** Gene ordinals of each tied slot's candidates, flattened per tied slot. */
        private val candidates: Array<IntArray> = Array(tied.size) { index ->
            val slot = tied[index]
            IntArray(outcome.slots[slot].candidates.size) {
                outcome.slots[slot].candidates[it].ordinal
            }
        }

        /** `[tiedIndex][candidate]` → bitmask of the donors carrying that gene. */
        private val carriers: Array<IntArray> = Array(tied.size) { index ->
            val slot = tied[index]
            IntArray(outcome.slots[slot].candidates.size) { candidate ->
                val gene = outcome.slots[slot].candidates[candidate]
                var mask = 0
                donors.forEachIndexed { donor, entry ->
                    if (entry.genome.genes[slot] == gene) mask = mask or (1 shl donor)
                }
                mask
            }
        }

        /** The settled slots packed once, since no ordering can move them. */
        private val settledCode: Int = run {
            var code = 0
            for (slot in 0 until Gene.SLOTS) {
                if (fixed[slot] >= 0) code = code or (fixed[slot] shl (slot * GENE_BITS))
            }
            code
        }

        /** Packed genome code → chance, accumulated across leaves. */
        private val tally = HashMap<Int, Double>()

        fun run(): RoundOutcomes {
            var all = 0
            var copies = 0
            donors.forEachIndexed { index, entry ->
                all = all or (1 shl index)
                copies += entry.count
            }
            walk(all, copies, size - 1, 1.0)

            val chances = HashMap<Genome, Double>(tally.size)
            tally.forEach { (code, chance) -> chances[unpack(code)] = chance }
            return RoundOutcomes(chances)
        }

        private fun walk(remaining: Int, copies: Int, rank: Int, chance: Double) {
            if (remaining == 0) {
                record(chance)
                return
            }
            for (index in 0 until size) {
                val bit = 1 shl index
                if (remaining and bit == 0) continue
                ranks[index] = rank
                val count = donors[index].count
                walk(
                    remaining = remaining and bit.inv(),
                    copies = copies - count,
                    rank = rank - 1,
                    chance = chance * count / copies,
                )
            }
        }

        /**
         * Resolve the genome this finishing order produces and bank its chance.
         *
         * A contested slot goes to the candidate whose **last** carrier finished
         * earliest: the candidates are level on weight by definition, so the one
         * that got there first is the one the game's strict `>` leaves standing.
         */
        private fun record(chance: Double) {
            var code = settledCode
            for (index in tied.indices) {
                val slot = tied[index]
                val genes = candidates[index]
                val masks = carriers[index]
                // Seeded with the first candidate rather than guarded: every
                // candidate of a tied slot is carried by a donor that survived
                // the contested filter, so the loop always improves on this.
                var winner = genes[0]
                var winnerRank = Int.MAX_VALUE
                for (candidate in genes.indices) {
                    val mask = masks[candidate]
                    var last = -1
                    for (donor in 0 until size) {
                        if (mask and (1 shl donor) != 0 && ranks[donor] > last) last = ranks[donor]
                    }
                    if (last in 0 until winnerRank) {
                        winnerRank = last
                        winner = genes[candidate]
                    }
                }
                code = code or (winner shl (slot * GENE_BITS))
            }
            tally[code] = (tally[code] ?: 0.0) + chance
        }

        private fun unpack(code: Int): Genome = Genome(
            (0 until Gene.SLOTS)
                .map { slot -> Gene.entries[(code shr (slot * GENE_BITS)) and GENE_MASK] }
                .toImmutableList()
        )
    }

    private companion object {
        /** Five gene types need three bits, and six of those fit an `Int`. */
        private const val GENE_BITS = 3
        private const val GENE_MASK = 0x7

        /**
         * Contested donors an arrangement may hold before this gives up.
         *
         * The walk is `n!` in this number, so eight is 40320 leaves — the same
         * ceiling `PlantingOrderPlanner` already accepts, and only reachable
         * when every donor of a full planter carries a contested gene. Past it
         * the caller keeps the slot-by-slot reading rather than letting one
         * arrangement cost a second.
         */
        private const val MAX_CLASSES = GeneticsRules.MAX_SUPPORTED_DONORS
    }
}
