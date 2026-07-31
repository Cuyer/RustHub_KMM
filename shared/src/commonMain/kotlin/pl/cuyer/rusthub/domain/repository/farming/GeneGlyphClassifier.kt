package pl.cuyer.rusthub.domain.repository.farming

import pl.cuyer.rusthub.data.farming.GeneBox
import pl.cuyer.rusthub.data.farming.GeneFrame
import pl.cuyer.rusthub.domain.model.farming.Gene

/** A read of one glyph, with how much the classifier trusts it. */
data class GlyphMatch(val gene: Gene, val confidence: Float)

/**
 * Reads the letter inside one already-located gene box.
 *
 * Split out from detection so the two can move independently: locating the row
 * is deterministic geometry that runs the same everywhere, while reading a
 * stylised glyph is the part that wants a platform text recogniser today and
 * might want a small bundled model later. Swapping the implementation must not
 * touch detection or the UI.
 *
 * Implementations are told whether the box is green or red via
 * [GeneBox.isBeneficial] and **must** honour it: the fill colour is much more
 * reliable than the letter, so the answer is a choice between three greens or
 * two reds, never all five.
 */
interface GeneGlyphClassifier {

    /**
     * Returns the best match, or `null` when the glyph cannot be read at all —
     * which is a normal outcome for a blurred or glared frame, not an error.
     */
    suspend fun classify(frame: GeneFrame, box: GeneBox): GlyphMatch?
}
