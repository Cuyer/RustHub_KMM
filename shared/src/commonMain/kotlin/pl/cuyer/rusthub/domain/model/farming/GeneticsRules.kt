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
    val centreDefends: Boolean = DEFAULT_CENTRE_DEFENDS,
) {

    init {
        require(greenWeight > 0 && redWeight > 0) { "Gene weights must be positive" }
        require(maxDonors in 1..MAX_SUPPORTED_DONORS) {
            "maxDonors must be in 1..$MAX_SUPPORTED_DONORS, got $maxDonors"
        }
    }

    fun weightOf(gene: Gene): Int = if (gene.isBeneficial) greenWeight else redWeight

    /**
     * The tally a slot's donors must **strictly exceed** to take it.
     *
     * With [centreDefends] the bar is the receiving plant's own gene, so a plant
     * defends what it already has: one green donor (3) never takes a slot from
     * anything, two greens (6) take it from anything, and one red (5) takes a
     * green slot but not a red one. Otherwise the bar is a constant one below
     * [threshold], which reproduces the older "reaching the threshold is enough"
     * reading exactly — a lone green lands on 3 and takes the slot.
     */
    fun barFor(centreGene: Gene): Int =
        if (centreDefends) weightOf(centreGene) else threshold - 1

    /**
     * The highest bar any middle plant can set.
     *
     * Donors clearing this in a slot take it whatever is sitting there, so a
     * round clearing it in **all six** slots resolves the same for every
     * possible middle plant — which is what lets a step say "any plant" instead
     * of naming one. Under [centreDefends] that is the weight of a red, because
     * a red is the heaviest gene a plant can hold; with the flat bar it
     * collapses to the constant every slot already faces.
     *
     * Stored rather than computed on read: the solver tests it once per node.
     */
    val highestBar: Int = Gene.entries.maxOf { barFor(it) }

    companion object {
        const val DEFAULT_GREEN_WEIGHT = 3
        const val DEFAULT_RED_WEIGHT = 5
        const val DEFAULT_THRESHOLD = 3

        /**
         * Whether the plant in the middle defends its own genes.
         *
         * **It does, and this is no longer reverse-engineering.** The whole
         * mechanic is 87 lines of `Assembly-CSharp/GrowableGenetics.cs`, and
         * every public decompile of it agrees:
         *
         * ```csharp
         * GrowableGene growableGene = growable.Genes.Genes[i];
         * GeneWeighting dominantGeneWeighting = GetDominantGeneWeighting(growable, list, i);
         * if (dominantGeneWeighting.Weighting >
         *     growable.Properties.Genes.Weights[(int)growableGene.Type].CrossBreedingWeight)
         * {
         *     growableGene.Set(dominantGeneWeighting.GeneType);
         * }
         * ```
         *
         * Three things fall out of those five lines. The bar is the receiving
         * plant's **own** gene, which is what this flag models. The comparison
         * is **strict**, so a level score leaves the slot alone — which is why
         * [barFor] is something the donors must exceed rather than reach. And
         * the receiving plant is excluded from the neighbour tally it is being
         * compared against (`!(neighbour == crossBreedingGrowable)` in
         * `GetDominantGeneWeighting`), so it defends at exactly one gene's
         * weight rather than joining in.
         *
         * The flat-bar model this replaced — `wgn.si/genetics/genetics-worker.js`
         * and its ports, no receiving plant and a constant threshold — is simply
         * wrong, and turning this off reproduces it only as a curiosity.
         *
         * What is still not primary is the numbers: `CrossBreedingWeight` is a
         * Unity ScriptableObject field, so 0.6 and 1.0 are community-derived
         * asset values rather than anything in the code. Hence [greenWeight] and
         * [redWeight] living in RemoteConfig.
         */
        const val DEFAULT_CENTRE_DEFENDS = true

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

        /**
         * How many donors can be placed without any two of them touching.
         *
         * Every plant resolves against its own neighbours, so donors set down
         * next to each other crossbreed as well and do not come back out of the
         * round intact. In a 3×3 exactly one arrangement avoids that — the four
         * corners, each touching the centre diagonally and nothing else — which
         * is why plans that stay at or under this are the ones whose donors can
         * be planted again next generation.
         */
        const val NON_ADJACENT_DONORS = 4

        val Default = GeneticsRules()
    }
}
