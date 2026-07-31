package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
import pl.cuyer.rusthub.domain.repository.farming.FrameRegion
import pl.cuyer.rusthub.domain.repository.farming.GeneGlyphClassifier
import pl.cuyer.rusthub.domain.repository.farming.GeneTextRecognizer

/**
 * Turns a camera frame into something the player can save.
 *
 * Two routes, tried in order, because they fail in completely different ways.
 *
 * The panel route looks for the game's six coloured slots. When it works it is
 * the better answer — the fill colour independently confirms whether each gene
 * is good, so a misread letter cannot turn a `W` into a `G`. But it only works
 * if the panel really is six solid coloured regions in a row.
 *
 * The text route just reads whatever letters are in the frame and picks out
 * anything shaped like a gene string. It assumes nothing about colour or
 * layout, so it covers a panel drawn differently than expected, and it is the
 * only route for genes written down somewhere — where there are usually several
 * at once.
 */
class GeneRecognizer(
    private val detector: GeneBoxDetector,
    private val classifier: GeneGlyphClassifier,
    private val textRecognizer: GeneTextRecognizer,
    private val textExtractor: GeneTextExtractor = GeneTextExtractor(),
) {

    /** Set by each [recognize] call so the caller can report what was seen. */
    var lastDiagnostics: GeneScanDiagnostics = GeneScanDiagnostics()
        private set

    /**
     * `null` means the frame held nothing usable, which is the ordinary case
     * while a shot is still being lined up rather than a failure.
     */
    suspend fun recognize(frame: GeneFrame): GeneScan? {
        val boxes = withContext(Dispatchers.Default) { detector.detectRow(frame) }
        val regions = withContext(Dispatchers.Default) { detector.countColouredRegions(frame) }

        if (boxes != null) {
            val slots = boxes.map { box ->
                val match = classifier.classify(frame, box)
                ScannedSlot(
                    gene = match?.gene,
                    confidence = match?.confidence ?: 0f,
                    isBeneficial = box.isBeneficial,
                )
            }
            lastDiagnostics = GeneScanDiagnostics(colouredRegions = regions)
            return GeneScan.Panel(GeneScanResult.of(slots))
        }

        val whole = textRecognizer.readText(frame)
        var text = whole
        var genomes = whole?.let { textExtractor.extract(it) }.orEmpty()

        // Nothing in the picture as a whole, so look again at the middle of it,
        // enlarged. A sensible shot of the plant panel leaves the gene row a
        // small share of the frame and its letters near the size at which they
        // stop resolving; reading just the part that holds them, blown up, is
        // what brings them back within range.
        if (genomes.isEmpty()) {
            val centre = frame.centreRegion()
            val zoomed = textRecognizer.readText(frame, centre)
            val fromZoom = zoomed?.let { textExtractor.extract(it) }.orEmpty()
            if (fromZoom.isNotEmpty()) {
                text = zoomed
                genomes = fromZoom
            } else if (whole == null) {
                text = zoomed
            }
        }

        lastDiagnostics = GeneScanDiagnostics(
            colouredRegions = regions,
            charactersRead = text?.length ?: 0,
            geneStringsFound = genomes.size,
        )
        return if (genomes.isEmpty()) null else GeneScan.Batch(genomes.toImmutableList())
    }

    /**
     * The middle of the frame, where whatever is being aimed at ends up. Wide
     * enough that the panel need not be centred precisely.
     */
    private fun GeneFrame.centreRegion(): FrameRegion {
        val insetX = (width * (1f - CentreFraction) / 2f).toInt()
        val insetY = (height * (1f - CentreFraction) / 2f).toInt()
        return FrameRegion(
            left = insetX,
            top = insetY,
            right = width - insetX,
            bottom = height - insetY,
        )
    }

    private companion object {
        /** Share of each side kept when re-reading the middle of the frame. */
        const val CentreFraction = 0.7f
    }
}
