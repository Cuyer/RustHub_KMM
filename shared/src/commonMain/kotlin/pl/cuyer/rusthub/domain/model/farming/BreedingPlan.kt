package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt

/** One genome placed in a planter, and how many copies of it go in. */
@Immutable
data class DonorPlacement(
    val genome: Genome,
    val count: Int,
) {
    init {
        require(count >= 1) { "A donor placement needs at least one plant, got $count" }
    }
}

/**
 * A single crossbreed round: fill a large planter with [donors] around [centre],
 * wait for the crossbreed stage, and the middle plant becomes [outcome].
 *
 * Which plant sits in the middle is a decision. It contributes nothing to the
 * tally — the crossbreed is computed from the donors alone — but it sets the bar
 * the donors have to clear in each slot, and it keeps every slot they cannot
 * take off it. So a slot the donors fail to win is not unresolved: it is
 * whatever the middle plant already held there.
 */
@Immutable
data class BreedingStep(
    val index: Int,
    val donors: ImmutableList<DonorPlacement>,
    val outcome: PredictedGenome,
    val result: Genome?,
    /**
     * Chance one planting of this step lands [result].
     *
     * Passed in rather than read off [outcome] because on the round that
     * *finishes* a plan it is a different number. The target is a composition,
     * so every ordering of it counts: six `[GYH]` slots finish a 3G/3Y plan 20
     * times in 729, not the 1 in 729 that hitting one named genome would take.
     * A round whose result feeds the next round as a donor keeps the stricter
     * number, because there the ordering is what the next round breeds from.
     *
     * The default is that stricter reading, so a step built without an opinion
     * costs what it always did.
     */
    val successProbability: Double = outcome.successProbability,
    /**
     * The plant that goes in the middle, or `null` when any plant will do.
     *
     * It sets the bar in every slot — the donors have to *outweigh* the gene it
     * already holds there, not merely reach a fixed threshold — and it keeps
     * every slot they cannot take. So a middle plant that already has the genes
     * you want is worth choosing, which is exactly what the earlier
     * donors-only model said could never matter.
     *
     * It stops mattering the moment the donors clear [GeneticsRules.highestBar]
     * in all six slots: nothing a plant can hold survives that, so the round
     * comes out the same whatever goes in the middle. Naming a clone anyway is
     * worse than useless — it reads as a requirement, and it spends the
     * library's best plant on the one position that gets overwritten. So a round
     * like that carries no centre, and the planter says "any plant".
     *
     * Note it is always *a* plant: the crossbreed rewrites the genes of a plant
     * that is already in the ground, so an empty middle slot produces nothing at
     * all.
     */
    val centre: Genome? = null,
    /**
     * The order to put the donors in, when order changes what the round rolls.
     *
     * `null` when it does not — see [PlantingOrder], which also explains why
     * this deliberately does not feed [successProbability].
     */
    val plantingOrder: PlantingOrder? = null,
) {
    /** Total plants this step puts in the planter, excluding the centre. */
    val donorCount: Int get() = donors.sumOf { it.count }

    /**
     * Donors that will not survive this round.
     *
     * Only [GeneticsRules.NON_ADJACENT_DONORS] fit in the planter without
     * touching each other; anything past that sits on an edge, crossbreeds with
     * its neighbours and comes out as something else. The plan is costed on
     * donors being reusable next generation, so this is the number of plants
     * that quietly costs the player extra.
     */
    val crowdedDonors: Int
        get() = (donorCount - GeneticsRules.NON_ADJACENT_DONORS).coerceAtLeast(0)

    /** True when this planting cannot come out as anything else. */
    val isCertain: Boolean get() = successProbability >= 1.0

    /** Expected plantings needed for this step to land, including retries. */
    val expectedAttempts: Double
        get() = successProbability.takeIf { it > 0.0 }?.let { 1.0 / it } ?: Double.POSITIVE_INFINITY
}

/**
 * An ordered path from the player's current library to [finalGenome].
 *
 * Plans are ranked by [expectedRounds], **not** step count. An ambiguous slot is
 * a gamble the player simply replants on failure, so a two-step deterministic
 * plan genuinely beats a one-step plan with a 25% chance — counting steps gets
 * that backwards.
 */
@Immutable
data class BreedingPlan(
    val id: String,
    val target: GeneTarget,
    val steps: ImmutableList<BreedingStep>,
    val finalGenome: Genome?,
    val finalOutcome: PredictedGenome,
    val reachesTarget: Boolean,
    val score: Double,
    /**
     * Expected plantings across the whole plan, retries included. Multiplied by
     * the crossbreed cycle time, this is the "how long will this actually take"
     * figure shown to the player.
     *
     * Passed in rather than summed from the steps because summing `1/P` prices
     * a miss at nothing: it is the cost of replanting one arrangement forever
     * and binning every plant that comes out wrong. A miss is a clone you now
     * own, so the pool grows every round and the next one is cheaper.
     * `AdaptiveRounds` prices that, and on the pool that exposed it the honest
     * figure is 7.24 rounds where the sum says 36.45.
     *
     * The default is the old sum, so a plan built without a valuation costs what
     * it always did — and since the valuation only ever lowers it, this is the
     * ceiling rather than an estimate that could drift either way.
     */
    val expectedRounds: Double = steps.sumOf { it.expectedAttempts },
) {
    val generations: Int get() = steps.size

    /**
     * [expectedRounds] as wall-clock minutes — the "how long will this actually
     * take" figure. Rounded here rather than at the call site so every surface
     * quotes the same number.
     */
    val expectedMinutes: Int get() = (expectedRounds * ROUND_DURATION_MINUTES).roundToInt()

    /** True when every step is a certainty. */
    val isDeterministic: Boolean get() = steps.all { it.outcome.isDeterministic }

    companion object {
        /**
         * Roughly how long a plant takes to reach the crossbreed stage. Used to
         * turn [expectedRounds] into a wall-clock estimate.
         */
        const val ROUND_DURATION_MINUTES = 20
    }
}
