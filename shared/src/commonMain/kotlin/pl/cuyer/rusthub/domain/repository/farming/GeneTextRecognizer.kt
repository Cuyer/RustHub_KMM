package pl.cuyer.rusthub.domain.repository.farming

import pl.cuyer.rusthub.data.farming.GeneFrame

/** A rectangle of a frame, in that frame's pixels. */
data class FrameRegion(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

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

    /**
     * All recognised text, or `null` when there is none.
     *
     * A [region] restricts the read to part of the frame, and implementations
     * are expected to enlarge it first. That matters because the gene row is
     * typically a small share of whatever is being photographed: in a normal
     * shot of the plant panel its letters land around a dozen pixels tall,
     * which is under what a recogniser can resolve, and blowing up the area
     * that actually holds them is what brings them back into range.
     */
    suspend fun readText(frame: GeneFrame, region: FrameRegion? = null): String?
}
