package pl.cuyer.rusthub.data.farming

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
import pl.cuyer.rusthub.domain.repository.farming.GeneGlyphClassifier

/**
 * Turns a camera frame into a proposed genome.
 *
 * Detection is pure integer work over the pixel buffer, so it runs on
 * [Dispatchers.Default] alongside the solver rather than blocking the camera's
 * analysis thread.
 */
class GeneRecognizer(
    private val detector: GeneBoxDetector,
    private val classifier: GeneGlyphClassifier,
) {

    /**
     * `null` when no gene row is visible — the ordinary case for most frames
     * while the player is still lining up the shot, so callers should treat it
     * as "keep looking" rather than a failure.
     *
     * A row that is found but whose letters cannot all be read still returns a
     * result: the fill colours alone tell the player which slots are good, and
     * the unread ones come back as `null` genes for them to fill in.
     */
    suspend fun recognize(frame: GeneFrame): GeneScanResult? {
        val boxes = withContext(Dispatchers.Default) { detector.detectRow(frame) } ?: return null
        val slots = boxes.map { box ->
            val match = classifier.classify(frame, box)
            ScannedSlot(
                gene = match?.gene,
                confidence = match?.confidence ?: 0f,
                isBeneficial = box.isBeneficial,
            )
        }
        return GeneScanResult.of(slots)
    }
}
