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
 * The predicted result of one crossbreed round — six [GeneOutcome]s.
 *
 * [successProbability] is the chance that a single planting rolls a genome
 * matching [bestCase] on every ambiguous slot. It is the product of each slot's
 * per-candidate probability, and is what the planner divides by to get the
 * *expected* number of attempts.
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
