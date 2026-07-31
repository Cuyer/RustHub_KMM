package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * What the paste field currently holds.
 *
 * [genomes] keeps input order and keeps duplicates. Three copies of one genome
 * in a paste is the player saying they hold three, and that count is exactly
 * what the solver reads to plant two of a kind against a `W` or `X` — folding
 * them into one would throw the information away.
 *
 * [rejected] carries the segments that are not gene strings so the field can say
 * how many were dropped instead of silently keeping the rest.
 */
@Immutable
data class ParsedGeneStrings(
    val genomes: ImmutableList<Genome> = persistentListOf(),
    val rejected: ImmutableList<String> = persistentListOf(),
    /** Whether the text is a list rather than one gene string. */
    val isBatch: Boolean = false,
)

/** Reads the paste field: one gene string, or several separated by `;`. */
object GeneStrings {

    /**
     * What separates one gene string from the next.
     *
     * `;` is the one to type. A newline and a comma are the same gesture
     * arriving from a note or a chat message, and neither can be part of a
     * genome, so accepting them costs nothing.
     *
     * A space is deliberately not a separator: [Genome.parseOrNull] strips
     * whitespace inside a segment, which is what lets `G G G Y Y Y` read as one
     * genome rather than six one-letter runs.
     */
    private const val SEPARATORS = ";,\n\r"

    fun parse(raw: String): ParsedGeneStrings {
        val genomes = mutableListOf<Genome>()
        val rejected = mutableListOf<String>()
        raw.split(*SEPARATORS.toCharArray()).forEach { segment ->
            val trimmed = segment.trim()
            if (trimmed.isEmpty()) return@forEach
            val genome = Genome.parseOrNull(trimmed)
            if (genome != null) genomes += genome else rejected += trimmed
        }
        return ParsedGeneStrings(
            genomes = genomes.toImmutableList(),
            rejected = rejected.toImmutableList(),
            // A separator anywhere means a list is being written, even one that
            // currently holds a single genome — so a half-typed list is not
            // added out from under the player on the sixth letter.
            isBatch = raw.any { it in SEPARATORS },
        )
    }
}
