package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable

/**
 * The crossbreeding constants, in one place so a game patch is a config push
 * rather than an app release. See `RemoteConfigKeys.FARMING_*`.
 *
 * ### Why integers
 *
 * The community model states these as `1.0` for `W`/`X` and `0.6` for
 * `G`/`Y`/`H`, with a `0.6` threshold. Resolving a slot depends on **exact
 * equality** between tallies (a tie means the game rolls randomly), and the
 * solver adds and subtracts weights incrementally as it walks the search tree.
 * With `Double`, `0.6` accumulates representation error, ties stop comparing
 * equal, and residue near `1e-16` makes empty slots look occupied — which
 * silently yields a *wrong optimum*, not a crash.
 *
 * Scaling by 5 gives exactly the same ordering (`3 == 3` adopts a lone green,
 * `6 > 5` lets two greens beat one red, `10 > 6` lets two reds win) and is exact
 * under integer addition and subtraction. Never widen these to floating point.
 */
@Immutable
data class GeneticsRules(
    val greenWeight: Int = DEFAULT_GREEN_WEIGHT,
    val redWeight: Int = DEFAULT_RED_WEIGHT,
    val threshold: Int = DEFAULT_THRESHOLD,
    val maxDonors: Int = DEFAULT_MAX_DONORS,
) {

    init {
        require(greenWeight > 0 && redWeight > 0) { "Gene weights must be positive" }
        require(maxDonors in 1..MAX_SUPPORTED_DONORS) {
            "maxDonors must be in 1..$MAX_SUPPORTED_DONORS, got $maxDonors"
        }
    }

    fun weightOf(gene: Gene): Int = if (gene.isBeneficial) greenWeight else redWeight

    companion object {
        const val DEFAULT_GREEN_WEIGHT = 3
        const val DEFAULT_RED_WEIGHT = 5
        const val DEFAULT_THRESHOLD = 3

        /**
         * A large planter holds 9 plants in a 3×3 grid; the centre plant is the
         * one with all 8 neighbours, so 8 is the most donors that can ever
         * influence a single plant.
         */
        const val DEFAULT_MAX_DONORS = 8

        /** Hard ceiling — the solver's fixed-size scratch buffers depend on it. */
        const val MAX_SUPPORTED_DONORS = 8

        /** Slots in a large planter box. */
        const val LARGE_PLANTER_SLOTS = 9

        val Default = GeneticsRules()
    }
}
