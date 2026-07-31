package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.Genome

/**
 * Pulls gene strings out of free text — a note on paper, a spreadsheet, a
 * Discord message on a monitor.
 *
 * This is the counterpart to [GeneBoxDetector]: that one reads the game's own
 * coloured panel one plant at a time, this one reads however many genomes happen
 * to be written down, which is usually the faster way to get a whole library in.
 *
 * Deliberately strict — exactly six valid letters, delimited by non-letters, no
 * confusion-table repair. Full-page recognition surfaces thousands of
 * characters, and a looser alphabet would start inventing genomes out of
 * ordinary words. A dropped token costs the player one retype; an invented one
 * silently corrupts their library and every plan built from it.
 */
class GeneTextExtractor {

    /**
     * Every distinct genome in [text], in the order it appears.
     *
     * A run longer than six valid letters is skipped rather than split: it could
     * be two genomes typed together or it could be noise, and there is no way to
     * tell which.
     */
    fun extract(text: String): List<Genome> {
        val found = LinkedHashSet<String>()
        var index = 0
        while (index < text.length) {
            if (!text[index].isLetter()) {
                index++
                continue
            }
            var end = index
            while (end < text.length && text[end].isLetter()) end++
            val run = text.substring(index, end)
            if (run.length == Gene.SLOTS && run.all { Gene.fromSymbol(it) != null }) {
                found += run.uppercase()
            }
            index = end
        }
        return found.mapNotNull(Genome::parseOrNull)
    }
}
