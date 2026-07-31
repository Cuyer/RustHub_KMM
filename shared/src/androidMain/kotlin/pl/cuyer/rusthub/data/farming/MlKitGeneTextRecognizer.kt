package pl.cuyer.rusthub.data.farming

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.repository.farming.FrameRegion
import pl.cuyer.rusthub.domain.repository.farming.GeneTextRecognizer
import kotlin.math.max
import kotlin.math.min

/**
 * Reads every letter in the frame with ML Kit's on-device Latin recogniser.
 *
 * Where [MlKitGeneGlyphClassifier] is handed one box at a time and told which
 * colour group it belongs to, this makes no assumption at all: it is pointed at
 * the picture and asked what it says. That is what lets the scanner work on
 * gene strings that were written down rather than rendered by the game, and it
 * is the route that still works when the in-game panel does not look the way
 * the box detector expects.
 *
 * Line structure is discarded and blocks are joined with newlines, because
 * [GeneTextExtractor] only cares about runs of letters between non-letters —
 * and flattening keeps a gene string that the recogniser split across two
 * blocks from being glued to its neighbour into one unusable twelve-letter run.
 */
class MlKitGeneTextRecognizer : GeneTextRecognizer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun readText(frame: GeneFrame, region: FrameRegion?): String? {
        val bitmap = withContext(Dispatchers.Default) { render(frame, region) } ?: return null
        val text = try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The Play-services recogniser downloads its model on first use and
            // fails until that lands. The caller already treats null as "nothing
            // readable", which is the right thing to show either way.
            return null
        }
        return text.textBlocks
            .joinToString("\n") { block -> block.lines.joinToString("\n") { it.text } }
            .takeIf { it.isNotBlank() }
    }

    /**
     * Crops to [region] and enlarges until the letters are worth reading.
     *
     * The gene row is a small part of any sensible shot of the panel — around a
     * sixth of the frame's width — which leaves its letters near a dozen pixels
     * tall even on a good capture, and under what the recogniser resolves.
     * Scaling up does not add detail, but it does put the strokes above the
     * size at which they are simply discarded.
     */
    private fun render(frame: GeneFrame, region: FrameRegion?): Bitmap? {
        val left = region?.left?.coerceIn(0, frame.width - 1) ?: 0
        val top = region?.top?.coerceIn(0, frame.height - 1) ?: 0
        val right = region?.right?.coerceIn(left + 1, frame.width) ?: frame.width
        val bottom = region?.bottom?.coerceIn(top + 1, frame.height) ?: frame.height
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        for (row in 0 until height) {
            val source = (top + row) * frame.width + left
            frame.pixels.copyInto(
                destination = pixels,
                destinationOffset = row * width,
                startIndex = source,
                endIndex = source + width,
            )
        }
        val cropped = createBitmap(width, height).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }

        val longest = max(width, height)
        if (longest >= TargetLongSide) return cropped
        val factor = min(MaxUpscale, TargetLongSide.toFloat() / longest)
        return cropped.scale((width * factor).toInt(), (height * factor).toInt())
    }

    /** Releases the recogniser's native resources. */
    fun close() {
        recognizer.close()
    }

    private companion object {
        /**
         * What the longer side is grown to before reading. Chosen so that a gene
         * row occupying roughly a sixth of the picture still lands well clear of
         * the size below which glyphs stop resolving.
         */
        const val TargetLongSide = 2600

        /** Past this, enlarging only smears whatever detail survived. */
        const val MaxUpscale = 4f
    }
}
