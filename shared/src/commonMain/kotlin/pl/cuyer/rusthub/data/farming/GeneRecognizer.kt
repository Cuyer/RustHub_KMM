package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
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

        val text = textRecognizer.readText(frame)
        val genomes = text?.let { textExtractor.extract(it) }.orEmpty()
        lastDiagnostics = GeneScanDiagnostics(
            colouredRegions = regions,
            charactersRead = text?.length ?: 0,
            geneStringsFound = genomes.size,
        )
        return if (genomes.isEmpty()) null else GeneScan.Batch(genomes.toImmutableList())
    }
}
