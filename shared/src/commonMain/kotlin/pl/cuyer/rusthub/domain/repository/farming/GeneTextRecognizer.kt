package pl.cuyer.rusthub.domain.repository.farming

import pl.cuyer.rusthub.data.farming.GeneFrame

/**
 * Reads all the text in a frame, with no assumption about how it is laid out.
 *
 * The counterpart to [GeneGlyphClassifier], which is only ever asked about one
 * already-located box. This one is what makes the scanner work on a gene string
 * written down somewhere — a note, a spreadsheet, a message on a monitor — and
 * it is also the fallback when the in-game panel does not match what the box
 * detector expects, since reading letters needs no colour model at all.
 */
interface GeneTextRecognizer {

    /** All recognised text, or `null` when the frame holds none. */
    suspend fun readText(frame: GeneFrame): String?
}
