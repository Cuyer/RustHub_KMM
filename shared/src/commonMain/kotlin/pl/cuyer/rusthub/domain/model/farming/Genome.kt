package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A concrete plant genome: exactly [Gene.SLOTS] known genes.
 *
 * Stored and displayed as its 6-letter string (`"GGGYYY"`). Slot **order does
 * not matter** to the game — two genomes with the same letters in a different
 * order behave identically — so [composition] is what comparisons and targets
 * should use, not the raw string.
 */
@Immutable
data class Genome(val genes: ImmutableList<Gene>) {

    init {
        require(genes.size == Gene.SLOTS) {
            "A genome has exactly ${Gene.SLOTS} genes, got ${genes.size}"
        }
    }

    /** The 6-letter representation, e.g. `"GGGYYY"`. */
    val symbols: String get() = buildString(Gene.SLOTS) { genes.forEach { append(it.symbol) } }

    /**
     * The same six letters in a fixed order, e.g. `"YYGYGG"` as `"GGGYYY"`.
     *
     * Slot order changes nothing about how a plant behaves, so anything holding
     * a genome up against a [GeneTarget] — which is a composition — has to show
     * it this way. `YYGYGG` printed beside a target of `GGGGYY` reads as a
     * shuffle when the actual difference is one gene, and the player cannot see
     * which without counting letters.
     *
     * Not a replacement for [symbols]: slot order is exactly what matters when a
     * genome is going back into a planter as a donor, because slot 3 only ever
     * fights slot 3.
     */
    val sortedSymbols: String
        get() = buildString(Gene.SLOTS) {
            val counts = composition
            Gene.entries.forEach { gene -> repeat(counts[gene.ordinal]) { append(gene.symbol) } }
        }

    /** How many of each gene this genome carries, indexed by [Gene.ordinal]. */
    val composition: IntArray
        get() = IntArray(Gene.entries.size).also { counts ->
            genes.forEach { counts[it.ordinal]++ }
        }

    /** True when every slot holds a beneficial gene — a "god" clone. */
    val isPerfect: Boolean get() = genes.all { it.isBeneficial }

    /** Count of `W`/`X` slots; the headline "how bad is this plant" number. */
    val badGeneCount: Int get() = genes.count { !it.isBeneficial }

    override fun toString(): String = symbols

    companion object {
        /**
         * Parse a 6-letter gene string. Whitespace and case are tolerated
         * because this backs paste-from-clipboard, where a genome arrives spaced
         * out or lower-case as often as not. [GeneStrings] splits a list into
         * segments before calling this, so a separator never reaches here.
         *
         * Returns `null` when the input is not exactly 6 valid gene letters.
         */
        fun parseOrNull(raw: String): Genome? {
            val cleaned = raw.filterNot { it.isWhitespace() }
            if (cleaned.length != Gene.SLOTS) return null
            val genes = cleaned.map { Gene.fromSymbol(it) ?: return null }
            return Genome(genes.toImmutableList())
        }

        fun of(vararg genes: Gene): Genome = Genome(genes.toList().toImmutableList())
    }
}
