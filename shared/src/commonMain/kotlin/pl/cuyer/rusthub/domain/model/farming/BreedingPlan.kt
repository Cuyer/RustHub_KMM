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
 * A single crossbreed round: fill a large planter with [donors] around any spare
 * plant, wait for the crossbreed stage, and that plant becomes [outcome].
 *
 * Which plant sits in the middle is not a decision. It contributes nothing to
 * the tally — the crossbreed is computed from the donors alone — and since every
 * donor puts its whole weight on one gene per slot, no slot can go unresolved
 * while there is at least one donor. The middle plant therefore keeps none of
 * its own genes.
 */
@Immutable
data class BreedingStep(
    val index: Int,
    val donors: ImmutableList<DonorPlacement>,
    val outcome: PredictedGenome,
    val result: Genome?,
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

    /** Chance one planting of this step rolls [result]. */
    val successProbability: Double get() = outcome.successProbability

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
) {
    val generations: Int get() = steps.size

    /**
     * Expected plantings across the whole plan, retries included. This is the
     * ranking key, and multiplied by the crossbreed cycle time it is the
     * "how long will this actually take" figure shown to the player.
     */
    val expectedRounds: Double get() = steps.sumOf { it.expectedAttempts }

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
