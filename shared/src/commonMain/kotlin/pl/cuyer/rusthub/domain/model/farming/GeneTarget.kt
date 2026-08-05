package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable

/**
 * The genome the player is breeding towards, expressed as a **composition**
 * rather than a string: the game does not care which slot a gene sits in, so
 * `GGGYYY` and `GYGYGY` are the same target.
 *
 * The counts do not have to sum to [Gene.SLOTS]. A target of 3G/3Y that sums to
 * 6 is a full "god clone" spec; a target of 2H that sums to 2 means "at least
 * two hardiness, fill the rest with anything beneficial".
 */
@Immutable
data class GeneTarget(
    val growth: Int = 0,
    val yield: Int = 0,
    val hardiness: Int = 0,
) {

    init {
        require(growth >= 0 && yield >= 0 && hardiness >= 0) {
            "Gene counts cannot be negative"
        }
        require(total <= Gene.SLOTS) {
            "A target cannot ask for more than ${Gene.SLOTS} genes, got $total"
        }
    }

    val total: Int get() = growth + yield + hardiness

    /**
     * True when the target names no gene at all.
     *
     * Not a missing target: [isSatisfiedBy] still demands a genome with no `W`
     * or `X`, so all-zero reads as "any six good genes, I do not mind which" —
     * a legitimate thing to breed for, and what the steppers produce when every
     * count is walked down to nothing. It needs its own name because [symbols]
     * comes back empty for it, and a screen printing that renders a blank where
     * the target should be.
     */
    val isUnconstrained: Boolean get() = total == 0

    /**
     * The composition this target is **ranked** by, which is not always the one
     * it is **satisfied** by.
     *
     * They come apart for exactly one target: the unconstrained one. "Six good
     * genes, I do not mind which" is a perfectly good thing to be *satisfied*
     * by — a god clone is a god clone, and a player who already holds one is
     * done — but it is no use at all for *ranking*, because it says every
     * all-green genome is as good as every other. `GGGGGG` grows fast and
     * gives almost nothing per harvest; `YYYYYY` gives plenty and takes its
     * time; `HHHHHH` does neither and shrugs off weather nobody was worried
     * about. Calling those three equal is how the screen came to report six
     * hardiness as the best a library could reach.
     *
     * So a target that names nothing is ranked as [Temperate] — the balanced
     * 3G/3Y clone, which is what a player who did not state a preference
     * actually wants and what the whole community means by "god clone". It
     * only ever breaks ties and points the search: [isSatisfiedBy] is untouched,
     * so an unconstrained target is still met by any clean genome and never
     * reports a shortfall against a composition the player never asked for.
     *
     * Every other target ranks by itself, because it already says what it wants.
     */
    val ranking: GeneTarget get() = if (isUnconstrained) Temperate else this

    /** The composition as its gene letters, e.g. `GGGYYY`. Empty when [isUnconstrained]. */
    val symbols: String
        get() = buildString {
            Gene.beneficial.forEach { gene -> repeat(countOf(gene)) { append(gene.symbol) } }
        }

    /** Desired count for [gene]; always 0 for the non-beneficial genes. */
    fun countOf(gene: Gene): Int = when (gene) {
        Gene.GROWTH -> growth
        Gene.YIELD -> yield
        Gene.HARDINESS -> hardiness
        Gene.WATER, Gene.EMPTY -> 0
    }

    fun isDesired(gene: Gene): Boolean = countOf(gene) > 0

    /**
     * Desired genes that appear in no genome in [genomes].
     *
     * Crossbreeding only ever redistributes genes the donors already carry — it
     * cannot invent a type nobody has. So a target asking for a gene absent from
     * the whole library is unreachable no matter how the planter is arranged,
     * and the player needs to go find a plant carrying it.
     */
    fun genesMissingFrom(genomes: List<Genome>): List<Gene> {
        val available = genomes.flatMapTo(mutableSetOf()) { it.genes }
        return Gene.beneficial.filter { countOf(it) > 0 && it !in available }
    }

    /**
     * True when this genome carries **at least** every gene the target asks for
     * and nothing bad.
     *
     * At-least rather than exactly, because that is what the counts mean: a
     * target of `2H` says two hardiness and four of whatever else is good, and
     * demanding `growth == 0` there would make it unreachable by construction —
     * six beneficial slots cannot hold two `H` and nothing else. This used to
     * demand equality, so every target totalling less than [Gene.SLOTS] was
     * permanently unsatisfiable while the UI happily let one be dialled in.
     *
     * A target totalling exactly [Gene.SLOTS] is unaffected: six beneficial
     * slots sum to six and so do the counts, so "at least" and "exactly" cannot
     * come apart — one gene above its count forces another below.
     */
    fun isSatisfiedBy(genome: Genome): Boolean {
        if (!genome.isPerfect) return false
        val counts = genome.composition
        return Gene.beneficial.all { gene -> counts[gene.ordinal] >= countOf(gene) }
    }

    /**
     * How far [genome] falls short, per gene, most-wanted first.
     *
     * Empty exactly when [isSatisfiedBy] holds for a genome with no `W`/`X`.
     * Exists so a screen can say *which* gene is missing instead of printing two
     * gene strings side by side and leaving the player to count letters — the
     * comparison is on counts, and a raw genome string is in slot order, so the
     * two do not line up by eye even when they differ by one gene.
     */
    fun shortfallFrom(genome: Genome): List<Pair<Gene, Int>> {
        val counts = genome.composition
        return Gene.beneficial.mapNotNull { gene ->
            val missing = countOf(gene) - counts[gene.ordinal]
            if (missing > 0) gene to missing else null
        }
    }

    companion object {
        /** The default outside the winter biome: fast growth, high yield. */
        val Temperate = GeneTarget(growth = 3, yield = 3)

        /** Cold biomes trade some growth for hardiness. */
        val Cold = GeneTarget(growth = 2, yield = 2, hardiness = 2)

        /** Maximum harvest per plant, ignoring growth time. */
        val MaxYield = GeneTarget(yield = 6)

        /** Fastest possible cycle, ignoring harvest size. */
        val MaxGrowth = GeneTarget(growth = 6)

        val presets: List<GeneTarget> = listOf(Temperate, Cold, MaxYield, MaxGrowth)
    }
}
