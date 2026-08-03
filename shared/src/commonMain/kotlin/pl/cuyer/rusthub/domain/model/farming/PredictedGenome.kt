package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * What a single slot resolves to after a crossbreed.
 *
 * - one candidate — deterministic, this gene is guaranteed;
 * - several candidates — the game picks uniformly at random between them;
 * - **no** candidates — nothing beat the threshold, so no crossbreed happens at
 *   this slot. The UI renders it as `?`.
 *
 * The last case needs an outcome built from no donors at all: every donor puts
 * its whole weight on one gene per slot and the lightest weight equals the
 * threshold, so one donor is enough to resolve every slot.
 */
@Immutable
data class GeneOutcome(val candidates: ImmutableList<Gene>) {

    val isUnchanged: Boolean get() = candidates.isEmpty()

    val isDeterministic: Boolean get() = candidates.size == 1

    /** The single guaranteed gene, or `null` when ambiguous or unchanged. */
    val certain: Gene? get() = candidates.singleOrNull()

    /** Probability that any one specific candidate is the one rolled. */
    val probabilityPerCandidate: Double
        get() = if (candidates.isEmpty()) 0.0 else 1.0 / candidates.size

    /** True when at least one possible result is a `W`/`X`. */
    val canBeBad: Boolean get() = candidates.any { !it.isBeneficial }

    companion object {
        val Unchanged = GeneOutcome(emptyList<Gene>().toImmutableList())

        fun of(gene: Gene): GeneOutcome = GeneOutcome(listOf(gene).toImmutableList())

        /** Expand a [Gene.bit] mask into an outcome. */
        fun fromMask(mask: Int): GeneOutcome =
            GeneOutcome(Gene.entries.filter { mask and it.bit != 0 }.toImmutableList())
    }
}

/**
 * One roll of a [PredictedGenome] that satisfies a target, and how often a
 * planting lands on one.
 */
@Immutable
data class TargetMatch(val genome: Genome, val probability: Double)

/**
 * The predicted result of one crossbreed round — six [GeneOutcome]s.
 *
 * There are two different questions to ask of this, and mixing them up is what
 * made the planner quote 64 rounds for a round it could finish in 36:
 *
 * - [bestCase] with [successProbability] — "which single genome is this most
 *   worth aiming at, and how often does that exact genome come up". The right
 *   question for a round whose result is a **donor** in the next one, because
 *   there slot order decides everything: slot 3 only ever fights slot 3.
 * - [matching] — "how often does a planting come out on target at all". The
 *   right question for the round that **finishes** a plan, because the target is
 *   a composition and the player is done either way.
 */
@Immutable
data class PredictedGenome(val slots: ImmutableList<GeneOutcome>) {

    init {
        require(slots.size == Gene.SLOTS) {
            "A predicted genome has exactly ${Gene.SLOTS} slots, got ${slots.size}"
        }
    }

    val isDeterministic: Boolean get() = slots.all { it.isDeterministic }

    /** True when at least one slot will not crossbreed at all. */
    val hasUnchangedSlots: Boolean get() = slots.any { it.isUnchanged }

    /**
     * Chance a single planting produces exactly the best-case genome.
     *
     * Slots that do not crossbreed are excluded: they are not a gamble, the
     * receiving plant simply keeps its own gene (which the planner chooses
     * deliberately via the centre plant).
     */
    val successProbability: Double
        get() = slots.fold(1.0) { acc, slot ->
            if (slot.isUnchanged) acc else acc * slot.probabilityPerCandidate
        }

    /**
     * The most favourable concrete genome this outcome can roll.
     *
     * `null` only when a slot did not crossbreed, which needs an outcome built
     * from no donors at all — the plant that would have kept its own gene there
     * is not part of this model.
     */
    fun bestCase(): Genome? {
        val resolved = slots.map { slot ->
            slot.candidates.maxByOrNull { gene ->
                // Prefer beneficial genes; among those keep the enum order stable.
                if (gene.isBeneficial) 10 - gene.ordinal else -gene.ordinal
            } ?: return null
        }
        return Genome(resolved.toImmutableList())
    }

    /**
     * The odds a planting comes out on [target], and one genome that does.
     *
     * The target is a **composition** — the game does not care which slot a gene
     * sits in, so `GGGYYY`, `GYGYGY` and `YYYGGG` are one and the same plant.
     * Six `[GYH]` slots therefore land on a 3G/3Y clone 20 times in 729, once
     * for every way of dealing three `G`s among six slots, where [bestCase]
     * names `GGGGGG` and [successProbability] reports the 1-in-729 chance of
     * that one genome — which is not even on target.
     *
     * `null` when nothing this can roll satisfies [target], which includes any
     * slot that did not crossbreed at all.
     *
     * Counted with a small table rather than by walking all 5⁶ rolls: `ways`
     * holds, per slot, how many ways the slots after it can still supply a given
     * number of each gene. That table also rebuilds the returned genome, so the
     * same outcome always names the same one.
     */
    fun matching(target: GeneTarget): TargetMatch? {
        // Six beneficial slots always sum to six, so a target asking for any
        // other total cannot be met exactly — see GeneTarget.isSatisfiedBy.
        if (target.total != Gene.SLOTS) return null
        if (slots.any { it.isUnchanged }) return null

        val want = IntArray(Gene.GREEN_COUNT) { target.countOf(Gene.entries[it]) }
        val span = IntArray(Gene.GREEN_COUNT) { want[it] + 1 }

        fun at(growth: Int, yield: Int, hardiness: Int): Int =
            (growth * span[1] + yield) * span[2] + hardiness

        val ways = Array(Gene.SLOTS + 1) { LongArray(span[0] * span[1] * span[2]) }
        ways[Gene.SLOTS][at(0, 0, 0)] = 1L
        for (slot in Gene.SLOTS - 1 downTo 0) {
            val candidates = slots[slot].candidates
            for (growth in 0 until span[0]) {
                for (yield in 0 until span[1]) {
                    for (hardiness in 0 until span[2]) {
                        var total = 0L
                        if (growth > 0 && Gene.GROWTH in candidates) {
                            total += ways[slot + 1][at(growth - 1, yield, hardiness)]
                        }
                        if (yield > 0 && Gene.YIELD in candidates) {
                            total += ways[slot + 1][at(growth, yield - 1, hardiness)]
                        }
                        if (hardiness > 0 && Gene.HARDINESS in candidates) {
                            total += ways[slot + 1][at(growth, yield, hardiness - 1)]
                        }
                        ways[slot][at(growth, yield, hardiness)] = total
                    }
                }
            }
        }

        val matches = ways[0][at(want[0], want[1], want[2])]
        if (matches == 0L) return null

        var growthLeft = want[0]
        var yieldLeft = want[1]
        var hardinessLeft = want[2]
        val genes = ArrayList<Gene>(Gene.SLOTS)
        for (slot in 0 until Gene.SLOTS) {
            // Some candidate must keep the roll completable — that is what a
            // non-zero `ways` entry means — so this only falls through if the
            // table is wrong, and then a null beats a genome that is not.
            val gene = Gene.beneficial.firstOrNull { candidate ->
                candidate in slots[slot].candidates && when (candidate) {
                    Gene.GROWTH -> growthLeft > 0 &&
                        ways[slot + 1][at(growthLeft - 1, yieldLeft, hardinessLeft)] > 0L
                    Gene.YIELD -> yieldLeft > 0 &&
                        ways[slot + 1][at(growthLeft, yieldLeft - 1, hardinessLeft)] > 0L
                    else -> hardinessLeft > 0 &&
                        ways[slot + 1][at(growthLeft, yieldLeft, hardinessLeft - 1)] > 0L
                }
            } ?: return null
            when (gene) {
                Gene.GROWTH -> growthLeft--
                Gene.YIELD -> yieldLeft--
                else -> hardinessLeft--
            }
            genes += gene
        }

        var rolls = 1L
        slots.forEach { rolls *= it.candidates.size }
        return TargetMatch(
            genome = Genome(genes.toImmutableList()),
            probability = matches.toDouble() / rolls.toDouble(),
        )
    }

    /** Render as 6 tokens, e.g. `"G"`, `"[GY]"`, `"?"` — matches the doc's notation. */
    val display: String
        get() = slots.joinToString("") { slot ->
            when {
                slot.isUnchanged -> "?"
                slot.isDeterministic -> slot.candidates.first().symbol.toString()
                else -> slot.candidates.joinToString("", "[", "]") { it.symbol.toString() }
            }
        }

    companion object {
        fun fromMasks(masks: IntArray): PredictedGenome {
            require(masks.size == Gene.SLOTS)
            return PredictedGenome(masks.map { GeneOutcome.fromMask(it) }.toImmutableList())
        }
    }
}
