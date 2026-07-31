package pl.cuyer.rusthub.data.farming

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.repository.farming.GeneTextRecognizer

/**
 * Reads every letter in the frame with ML Kit's on-device Latin recogniser.
 *
 * Where [MlKitGeneGlyphClassifier] is handed one box at a time and told which
 * colour group it belongs to, this makes no assumption at all: it is pointed at
 * the whole picture and asked what it says. That is what lets the scanner work
 * on gene strings that were written down rather than rendered by the game, and
 * it is the route that still works when the in-game panel does not look the way
 * the box detector expects.
 *
 * Line structure is discarded and blocks are joined with newlines, because
 * [GeneTextExtractor] only cares about runs of letters between non-letters —
 * and flattening keeps a gene string that the recogniser split across two
 * blocks from being glued to its neighbour into one unusable twelve-letter run.
 */
class MlKitGeneTextRecognizer : GeneTextRecognizer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun readText(frame: GeneFrame): String? {
        val bitmap = withContext(Dispatchers.Default) { render(frame) }
        val text = try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The Play-services recogniser downloads its model on first use and
            // fails until that lands. At camera frame rate that is noise, and
            // the caller already treats null as "keep looking".
            return null
        }
        return text.textBlocks
            .joinToString("\n") { block -> block.lines.joinToString("\n") { it.text } }
            .takeIf { it.isNotBlank() }
    }

    private fun render(frame: GeneFrame): Bitmap =
        createBitmap(frame.width, frame.height).apply {
            setPixels(frame.pixels, 0, frame.width, 0, 0, frame.width, frame.height)
        }

    /** Releases the recogniser's native resources. */
    fun close() {
        recognizer.close()
    }
}
