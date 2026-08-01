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

    /** The composition as its gene letters, e.g. `GGGYYY`. */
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

    /** True when this genome is exactly the target composition. */
    fun isSatisfiedBy(genome: Genome): Boolean {
        if (!genome.isPerfect) return false
        val counts = genome.composition
        return counts[Gene.GROWTH.ordinal] == growth &&
            counts[Gene.YIELD.ordinal] == yield &&
            counts[Gene.HARDINESS.ordinal] == hardiness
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
