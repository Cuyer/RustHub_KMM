package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One located gene slot. [isBeneficial] comes from the fill colour alone. */
data class GeneBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val isBeneficial: Boolean,
) {
    val width: Int get() = right - left + 1
    val height: Int get() = bottom - top + 1
    val centreX: Int get() = (left + right) / 2
    val centreY: Int get() = (top + bottom) / 2
}

/**
 * Finds the row of six gene slots in a camera frame.
 *
 * The in-game panel is an unusually friendly target: six similar boxes on one
 * horizontal line, filled green for `G`/`Y`/`H` and red for `W`/`X`, with a
 * light letter inside. That means the fill colour alone already answers "is
 * this gene good or bad", which halves the work left for the glyph classifier —
 * it only ever has to separate three greens or two reds, never all five.
 *
 * Nothing here reads the letters; that is [GeneGlyphClassifier]'s job.
 */
class GeneBoxDetector(
    private val minBrightness: Int = DEFAULT_MIN_BRIGHTNESS,
    private val minAreaFraction: Double = DEFAULT_MIN_AREA_FRACTION,
) {

    /**
     * The six slots left-to-right, or `null` when the frame does not clearly
     * show a full row.
     *
     * Returning `null` rather than a partial answer is deliberate: a row running
     * off the edge of the frame would otherwise be read as though the missing
     * slots did not exist, and a wrong genome silently produces a wrong
     * breeding plan.
     */
    fun detectRow(frame: GeneFrame): List<GeneBox>? {
        val mask = buildMask(frame)
        val minArea = max(MIN_ABSOLUTE_AREA, (frame.width * frame.height * minAreaFraction).toInt())
        val candidates = components(mask, frame.width, frame.height, minArea)
            .filter { box ->
                val ratio = box.width.toDouble() / box.height
                ratio in MIN_ASPECT..MAX_ASPECT
            }
        return pickRow(candidates)
    }

    /**
     * How many coloured regions of a plausible size the frame holds at all,
     * ignoring whether any of them line up into a row.
     *
     * Purely diagnostic. Zero here says the frame is not being segmented — bad
     * light, or a panel that simply is not solid coloured blocks. A healthy
     * count with no row says the regions are there but not regular enough,
     * which is a framing problem. Those two need opposite fixes, and without
     * this the player cannot tell them apart.
     */
    fun countColouredRegions(frame: GeneFrame): Int {
        val mask = buildMask(frame)
        val minArea = max(MIN_ABSOLUTE_AREA, (frame.width * frame.height * minAreaFraction).toInt())
        return components(mask, frame.width, frame.height, minArea).size
    }

    private fun buildMask(frame: GeneFrame): ByteArray {
        val mask = ByteArray(frame.width * frame.height)
        for (i in mask.indices) {
            mask[i] = classify(frame.red(i), frame.green(i), frame.blue(i))
        }
        return mask
    }

    /**
     * Ratio dominance rather than an additive margin.
     *
     * An additive margin misreads the light glyph inside a box as soon as the
     * frame picks up a colour cast — photographing a monitor warms a white
     * (235,235,230) to something like (255,230,197), where red beats the other
     * channels by more than any sane margin even though the pixel is plainly
     * white, and those pixels then merge into the red blobs. Comparing ratios
     * keeps near-neutral pixels neutral however the whole frame is tinted.
     * Integer math throughout: `x * 4 >= y * 5` is a 1.25 ratio without floats.
     */
    private fun classify(r: Int, g: Int, b: Int): Byte {
        if (r < minBrightness && g < minBrightness && b < minBrightness) return NONE
        if (g >= minBrightness && g * 4 >= r * 5 && g * 4 >= b * 5) return GREEN
        if (r >= minBrightness && r * 4 >= g * 5 && r * 4 >= b * 5) return RED
        return NONE
    }

    /**
     * 4-connected labelling over an explicit stack. Recursion would blow the
     * stack the first time a frame is mostly one colour — a wall filling the
     * viewfinder is a single component of a million pixels.
     *
     * The frontier is a primitive `IntArray` rather than an `ArrayDeque<Int>`
     * for the same reason: the deque boxes every entry, and since a pixel is
     * marked seen as it is pushed, the frontier grows with the component's
     * area. That same wall would push most of a million boxed `Integer`s, once
     * per frame — which is the heap version of the overflow this avoids.
     * Sized to the mask, so it can never need to grow.
     */
    private fun components(mask: ByteArray, width: Int, height: Int, minArea: Int): List<GeneBox> {
        val seen = BooleanArray(mask.size)
        val stack = IntArray(mask.size)
        var stackTop = 0
        val found = mutableListOf<GeneBox>()

        for (start in mask.indices) {
            if (seen[start] || mask[start] == NONE) continue
            val colour = mask[start]
            stack[stackTop++] = start
            seen[start] = true

            var left = start % width
            var right = left
            var top = start / width
            var bottom = top
            var area = 0

            while (stackTop > 0) {
                val p = stack[--stackTop]
                area++
                val x = p % width
                val y = p / width
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y

                if (x > 0 && !seen[p - 1] && mask[p - 1] == colour) {
                    seen[p - 1] = true
                    stack[stackTop++] = p - 1
                }
                if (x < width - 1 && !seen[p + 1] && mask[p + 1] == colour) {
                    seen[p + 1] = true
                    stack[stackTop++] = p + 1
                }
                if (y > 0 && !seen[p - width] && mask[p - width] == colour) {
                    seen[p - width] = true
                    stack[stackTop++] = p - width
                }
                if (y < height - 1 && !seen[p + width] && mask[p + width] == colour) {
                    seen[p + width] = true
                    stack[stackTop++] = p + width
                }
            }

            if (area >= minArea) {
                found += GeneBox(left, top, right, bottom, isBeneficial = colour == GREEN)
            }
        }
        return found
    }

    /**
     * Pick the six boxes that actually form the gene row.
     *
     * A real screenshot is full of other coloured rectangles — health bars, hot
     * bar slots, icons — so "green or red blob" is not enough on its own. The
     * row is identified by being *regular*: six boxes of near-equal height on
     * one horizontal line, evenly spaced. Every candidate is tried as an anchor
     * and the most uniform window wins.
     */
    private fun pickRow(boxes: List<GeneBox>): List<GeneBox>? {
        if (boxes.size < Gene.SLOTS) return null
        var best: List<GeneBox>? = null
        var bestScore = Double.MAX_VALUE

        for (anchor in boxes) {
            val sameLine = boxes.filter { box ->
                abs(box.centreY - anchor.centreY) <= anchor.height * LINE_TOLERANCE &&
                    box.height.toDouble() / anchor.height in MIN_HEIGHT_RATIO..MAX_HEIGHT_RATIO
            }.sortedBy { it.left }
            if (sameLine.size < Gene.SLOTS) continue

            for (offset in 0..sameLine.size - Gene.SLOTS) {
                val window = sameLine.subList(offset, offset + Gene.SLOTS)
                val score = uniformity(window) ?: continue
                if (score < bestScore) {
                    bestScore = score
                    best = window.toList()
                }
            }
        }
        return best
    }

    /** Lower is more evenly spaced and sized; `null` rejects the window. */
    private fun uniformity(window: List<GeneBox>): Double? {
        var minGap = Int.MAX_VALUE
        var maxGap = Int.MIN_VALUE
        for (i in 0 until window.size - 1) {
            val gap = window[i + 1].centreX - window[i].centreX
            if (gap <= 0) return null
            minGap = min(minGap, gap)
            maxGap = max(maxGap, gap)
        }
        val gapSpread = maxGap.toDouble() / minGap
        if (gapSpread > MAX_SPREAD) return null

        val heights = window.map { it.height }
        val heightSpread = heights.max().toDouble() / heights.min()
        if (heightSpread > MAX_SPREAD) return null

        return gapSpread + heightSpread
    }

    companion object {
        private const val NONE: Byte = 0
        private const val GREEN: Byte = 1
        private const val RED: Byte = 2

        /** Below this on every channel the pixel is shadow, and its hue is noise. */
        const val DEFAULT_MIN_BRIGHTNESS = 40

        /** Blobs smaller than this share of the frame are specular noise. */
        const val DEFAULT_MIN_AREA_FRACTION = 0.00015

        private const val MIN_ABSOLUTE_AREA = 8
        private const val MIN_ASPECT = 0.45
        private const val MAX_ASPECT = 2.2
        private const val LINE_TOLERANCE = 0.6
        private const val MIN_HEIGHT_RATIO = 0.6
        private const val MAX_HEIGHT_RATIO = 1.7
        private const val MAX_SPREAD = 1.6
    }
}
