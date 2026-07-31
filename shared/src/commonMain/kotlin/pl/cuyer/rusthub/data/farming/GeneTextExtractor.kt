package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.Genome

/**
 * Pulls gene strings out of recognised text.
 *
 * Covers the two ways they appear. The game's own panel spaces the letters out
 * and joins them with dashes — `GENETICS  G - Y - G - W - Y - W` — while a note,
 * a spreadsheet or a message usually writes them together as `GGGYYY`. Both
 * arrive here as plain text, which is what makes this route independent of how
 * anything is drawn or coloured.
 *
 * Deliberately strict: exactly six gene letters, and prose must never produce a
 * genome. Recognising a whole screen surfaces thousands of characters, and an
 * invented genome silently corrupts the library and every plan built on it,
 * where a dropped one costs a retype.
 */
class GeneTextExtractor {

    private sealed interface Token {
        data class Letters(val value: String) : Token
        data class Gap(val value: String) : Token
    }

    /** Every distinct genome in [text], in the order it appears. */
    fun extract(text: String): List<Genome> {
        val tokens = tokenize(text)
        val found = LinkedHashSet<String>()
        var index = 0

        while (index < tokens.size) {
            val token = tokens[index]
            if (token !is Token.Letters) {
                index++
                continue
            }
            val run = token.value.uppercase()

            if (run.length == Gene.SLOTS && run.all { Gene.fromSymbol(it) != null }) {
                found += run
                index++
                continue
            }

            if (run.length == 1 && Gene.fromSymbol(run[0]) != null) {
                index = readSeparatedRun(tokens, index, found)
                continue
            }
            index++
        }
        return found.mapNotNull(Genome::parseOrNull)
    }

    /**
     * Reads single gene letters joined by separators, and returns the index to
     * continue from.
     *
     * A run of any length other than six is consumed rather than skipped past,
     * so a longer one cannot be re-scanned from its second letter into a false
     * six-letter window.
     */
    private fun readSeparatedRun(
        tokens: List<Token>,
        start: Int,
        found: MutableSet<String>,
    ): Int {
        val letters = StringBuilder((tokens[start] as Token.Letters).value.uppercase())
        var index = start + 1

        while (index + 1 < tokens.size) {
            val gap = tokens[index] as? Token.Gap ?: break
            if (!gap.value.all { it in SEPARATORS }) break
            val next = tokens[index + 1] as? Token.Letters ?: break
            if (next.value.length != 1) break
            val gene = Gene.fromSymbol(next.value[0]) ?: break
            letters.append(gene.symbol)
            index += 2
        }

        if (letters.length == Gene.SLOTS) found += letters.toString()
        return if (letters.length > 1) index + 1 else start + 1
    }

    private fun tokenize(text: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < text.length) {
            val start = index
            if (text[index].isLetter()) {
                while (index < text.length && text[index].isLetter()) index++
                tokens += Token.Letters(text.substring(start, index))
            } else {
                while (index < text.length && !text[index].isLetter()) index++
                tokens += Token.Gap(text.substring(start, index))
            }
        }
        return tokens
    }

    private companion object {
        /**
         * What may sit between two gene letters.
         *
         * A line break is deliberately absent: it is what keeps two genomes
         * written on two lines from being welded into one twelve-letter run,
         * which would then be discarded as ambiguous and lose both.
         */
        val SEPARATORS = setOf(
            ' ', '\t', '-', '–', '—', '·', '•', '|', '/', ',', '.',
        )
    }
}
