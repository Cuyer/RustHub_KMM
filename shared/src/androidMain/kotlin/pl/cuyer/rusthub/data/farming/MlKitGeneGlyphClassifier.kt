package pl.cuyer.rusthub.data.farming

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.ScannedSlot
import pl.cuyer.rusthub.domain.repository.farming.GeneGlyphClassifier
import pl.cuyer.rusthub.domain.repository.farming.GlyphMatch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Reads gene letters with ML Kit's on-device Latin text recogniser.
 *
 * Three decisions carry the accuracy here, and all three come from the fact
 * that a general-purpose text recogniser is being pointed at a single stylised
 * character rather than at a page of prose:
 *
 * 1. **One crop per box.** Recognising the whole frame and slicing the returned
 *    string by position is far worse: the recogniser merges neighbouring boxes
 *    into one "word", drops the ones it likes least, and reorders anything it
 *    reads as a separate line. Handing it one large glyph at a time removes the
 *    splitting problem entirely.
 * 2. **The colour prior is law.** [GeneBox.isBeneficial] comes from the fill,
 *    which survives blur and glare that destroy the letter, so the answer is
 *    only ever a choice between three greens or two reds. That also lets one
 *    reading map to different genes per group — `M` is a mangled `H` on green
 *    and a mangled `W` on red — which a group-blind table could not express.
 * 3. **Confusion before surrender.** The in-game font at phone-camera scale
 *    misreads in a small, stable set of ways, so a near-miss is mapped through
 *    [GREEN_TABLE] / [RED_TABLE] rather than thrown away.
 *
 * The returned confidence is an ordinal trust tier, not a probability: ML Kit's
 * per-element confidence is unpopulated for the on-device Latin model, so there
 * is nothing real to pass through. The tiers are placed either side of
 * [ScannedSlot.CONFIDENT_THRESHOLD] so that only genuinely shaky reads are
 * pushed at the player for review — see [EXACT], [CONFUSED] and [BLOB].
 */
class MlKitGeneGlyphClassifier : GeneGlyphClassifier {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun classify(frame: GeneFrame, box: GeneBox): GlyphMatch? {
        val glyph = withContext(Dispatchers.Default) { render(frame, box) } ?: return null
        val text = try {
            recognizer.process(InputImage.fromBitmap(glyph, 0)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The Play-services recogniser downloads its model on first use and
            // fails until that lands. At camera frame rate that is noise rather
            // than a fault, and callers already treat null as "keep looking".
            return null
        }
        return match(text, box.isBeneficial)
    }

    /**
     * The recogniser owns native resources and is expensive to build, so it is
     * created once and released with whatever scope holds this classifier.
     */
    fun close() {
        recognizer.close()
    }

    /**
     * Crop, binarise and upscale one box into something the recogniser can read.
     *
     * The threshold is computed over the box interior only, so that whatever
     * surrounds the box — dark HUD, a bright wall — cannot drag it. Rendering
     * the result as black on white also normalises away the frame's alpha and
     * colour cast, which the recogniser would otherwise have to cope with.
     */
    private fun render(frame: GeneFrame, box: GeneBox): Bitmap? {
        val padX = (box.width * PAD_FRACTION).roundToInt()
        val padY = (box.height * PAD_FRACTION).roundToInt()
        val left = max(0, box.left - padX)
        val top = max(0, box.top - padY)
        val right = min(frame.width - 1, box.right + padX)
        val bottom = min(frame.height - 1, box.bottom + padY)
        val width = right - left + 1
        val height = bottom - top + 1
        if (width < MIN_CROP_SIDE || height < MIN_CROP_SIDE) return null

        val threshold = otsuThreshold(frame, box)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val source = (top + y) * frame.width + left
            val target = y * width
            for (x in 0 until width) {
                pixels[target + x] =
                    if (frame.luminance(source + x) > threshold) FOREGROUND else BACKGROUND
            }
        }

        val crop = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        // ML Kit does badly on glyphs a few dozen pixels tall; a filtered upscale
        // costs a fraction of a millisecond and buys a large jump in hit rate.
        val shortSide = min(width, height)
        val scale = min(MAX_SCALE, max(1, (TARGET_SHORT_SIDE + shortSide - 1) / shortSide))
        if (scale == 1) return crop
        return Bitmap.createScaledBitmap(crop, width * scale, height * scale, true)
    }

    /** Otsu's method over the box interior: fill is the mass, glyph the bright tail. */
    private fun otsuThreshold(frame: GeneFrame, box: GeneBox): Int {
        val histogram = IntArray(LEVELS)
        for (y in box.top..box.bottom) {
            val row = y * frame.width
            for (x in box.left..box.right) {
                histogram[frame.luminance(row + x)]++
            }
        }

        val total = box.width * box.height
        var sum = 0L
        for (level in 0 until LEVELS) sum += level.toLong() * histogram[level]

        var darkWeight = 0
        var darkSum = 0L
        var best = 0
        var bestVariance = -1.0
        for (level in 0 until LEVELS) {
            darkWeight += histogram[level]
            if (darkWeight == 0) continue
            val lightWeight = total - darkWeight
            if (lightWeight == 0) break
            darkSum += level.toLong() * histogram[level]
            val darkMean = darkSum.toDouble() / darkWeight
            val lightMean = (sum - darkSum).toDouble() / lightWeight
            val spread = darkMean - lightMean
            val variance = darkWeight.toDouble() * lightWeight * spread * spread
            if (variance > bestVariance) {
                bestVariance = variance
                best = level
            }
        }
        return best
    }

    /**
     * Best reading across everything the recogniser returned for this crop.
     *
     * Candidates are walked in ML Kit's own order and only a *strictly* better
     * tier replaces the incumbent, so ties fall to whatever it ranked first.
     */
    private fun match(text: Text, isBeneficial: Boolean): GlyphMatch? {
        val table = if (isBeneficial) GREEN_TABLE else RED_TABLE
        var best: GlyphMatch? = null
        for (block in text.textBlocks) {
            for (line in block.lines) {
                for (element in line.elements) {
                    val candidate = normalise(element.text)
                    if (candidate.isEmpty()) continue
                    val match = resolve(candidate, table) ?: continue
                    val current = best
                    if (current == null || match.confidence > current.confidence) {
                        best = match
                    }
                }
            }
        }
        return best
    }

    /**
     * Drops what a lone glyph can never be — spaces, quotes, dots, brackets the
     * recogniser sprinkles around it — while keeping the punctuation the
     * confusion tables actually key on.
     */
    private fun normalise(raw: String): String = raw.uppercase().filter { char ->
        char.isLetterOrDigit() || char in SYMBOL_GLYPHS
    }

    private fun resolve(candidate: String, table: Map<String, Gene>): GlyphMatch? {
        table[candidate]?.let { gene ->
            val exact = candidate.length == 1 && candidate[0] == gene.symbol
            return GlyphMatch(gene, if (exact) EXACT else CONFUSED)
        }
        // A longer run means neighbouring boxes bled into the crop, or the
        // recogniser decorated the glyph; the first readable character is the
        // best guess left, and the tier says so.
        for (char in candidate) {
            table[char.toString()]?.let { return GlyphMatch(it, BLOB) }
        }
        return null
    }

    private companion object {
        /**
         * How the in-game font fails at phone-camera scale, per fill colour.
         *
         * Keys are normalised (uppercased, punctuation-stripped) readings; the
         * multi-character keys are the recogniser splitting one glyph in two.
         * Each key resolves to exactly one gene *within its group*, which is
         * what makes a confusion hit trustworthy enough to accept.
         */
        private val GREEN_TABLE = mapOf(
            "G" to Gene.GROWTH,
            "6" to Gene.GROWTH,
            "C" to Gene.GROWTH,
            "O" to Gene.GROWTH,
            "0" to Gene.GROWTH,
            "Q" to Gene.GROWTH,
            "Y" to Gene.YIELD,
            "V" to Gene.YIELD,
            "U" to Gene.YIELD,
            "4" to Gene.YIELD,
            "7" to Gene.YIELD,
            "H" to Gene.HARDINESS,
            "N" to Gene.HARDINESS,
            "M" to Gene.HARDINESS,
            "#" to Gene.HARDINESS,
            "LL" to Gene.HARDINESS,
        )

        private val RED_TABLE = mapOf(
            "W" to Gene.WATER,
            "VV" to Gene.WATER,
            "M" to Gene.WATER,
            "X" to Gene.EMPTY,
            "K" to Gene.EMPTY,
            "*" to Gene.EMPTY,
            "%" to Gene.EMPTY,
            "+" to Gene.EMPTY,
        )

        /** Kept through normalisation because the tables key on them. */
        private const val SYMBOL_GLYPHS = "#*%+"

        /** The recogniser read the gene's own letter, in the group the fill implies. */
        private const val EXACT = 1f

        /**
         * A known look-alike. Above [ScannedSlot.CONFIDENT_THRESHOLD] because
         * the colour prior leaves the mapping unambiguous — forcing review on
         * every stylised near-miss would mean reviewing most scans.
         */
        private const val CONFUSED = 0.75f

        /**
         * One character picked out of a longer run. Deliberately below
         * [ScannedSlot.CONFIDENT_THRESHOLD]: the crop held something the
         * recogniser did not see as a single glyph, so the player checks it.
         */
        private const val BLOB = 0.5f

        private const val LEVELS = 256
        private const val PAD_FRACTION = 0.08
        private const val TARGET_SHORT_SIDE = 128
        private const val MIN_CROP_SIDE = 6
        private const val MAX_SCALE = 24
        private const val FOREGROUND = 0xFF000000.toInt()
        private const val BACKGROUND = 0xFFFFFFFF.toInt()
    }
}
