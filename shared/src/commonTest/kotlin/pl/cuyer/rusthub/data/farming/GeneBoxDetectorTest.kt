package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeneBoxDetectorTest {

    private val detector = GeneBoxDetector()

    // ------------------------------------------------------------- detection

    @Test
    fun aRowOfBeneficialGenesIsReadAsSixGreenSlots() {
        val row = assertRow("GGGYYY", detector.detectRow(geneRow("GGGYYY")))

        assertTrue(row.all { it.isBeneficial })
        // Nothing perturbs this scene, so the bounds are exactly what was drawn.
        row.forEachIndexed { index, box ->
            assertEquals(ORIGIN_X + index * BOX_PITCH, box.left)
            assertEquals(ORIGIN_Y, box.top)
            assertEquals(BOX_WIDTH, box.width)
            assertEquals(BOX_HEIGHT, box.height)
        }
    }

    @Test
    fun aMixedRowKeepsTheBeneficialFlagPerSlot() {
        val row = assertRow("GGYYHX", detector.detectRow(geneRow("GGYYHX")))

        assertEquals(listOf(true, true, true, true, true, false), row.map { it.isBeneficial })
    }

    @Test
    fun aRowOfHarmfulGenesIsReadAsSixRedSlots() {
        val row = assertRow("WWXXWX", detector.detectRow(geneRow("WWXXWX")))

        assertTrue(row.none { it.isBeneficial })
    }

    @Test
    fun aDistantSmallRowIsStillFound() {
        val frame = geneRow(
            pattern = "GYHWXG",
            boxWidth = SMALL_BOX_WIDTH,
            boxHeight = SMALL_BOX_HEIGHT,
            gap = SMALL_BOX_GAP,
            originX = 60,
            originY = 120,
        )

        val row = assertRow("GYHWXG", detector.detectRow(frame))

        assertTrue(row.all { it.width == SMALL_BOX_WIDTH && it.height == SMALL_BOX_HEIGHT })
    }

    @Test
    fun aCloseUpLargeRowIsStillFound() {
        val frame = geneRow(
            pattern = "GYHWXG",
            boxWidth = LARGE_BOX_WIDTH,
            boxHeight = LARGE_BOX_HEIGHT,
            gap = LARGE_BOX_GAP,
            originX = 50,
            originY = 160,
        )

        val row = assertRow("GYHWXG", detector.detectRow(frame))

        assertTrue(row.all { it.width == LARGE_BOX_WIDTH && it.height == LARGE_BOX_HEIGHT })
    }

    @Test
    fun sensorNoiseDoesNotBreakDetection() {
        assertRow("GGYYHX", detector.detectRow(geneRow("GGYYHX", noise = NOISE)))
    }

    @Test
    fun perBoxJitterDoesNotBreakDetection() {
        assertRow("GGYYHX", detector.detectRow(geneRow("GGYYHX", jitter = JITTER)))
    }

    @Test
    fun noiseAndJitterTogetherDoNotBreakDetection() {
        val frame = geneRow("GGYYHX", jitter = JITTER, noise = NOISE)

        assertRow("GGYYHX", detector.detectRow(frame))
    }

    /**
     * The monitor-photograph case, and the reason the mask compares channel
     * ratios instead of subtracting an additive margin.
     *
     * A warm cast lifts the light glyph inside every box from (235,235,230) to
     * (255,230,197). An additive rule reads that red lead as "red", so every
     * green slot gains a red blob sharing its box's exact centre; those blobs
     * are large enough to survive the height filter, so each candidate window
     * pairs a box with its own glyph at a zero-width gap and the row is
     * rejected outright. Comparing ratios keeps a near-neutral pixel neutral
     * however the frame is tinted, leaving each slot the clean ring the row is
     * recognised by.
     */
    @Test
    fun aWarmColourCastStillReadsTheRow() {
        val row = assertRow("GGYYHX", detector.detectRow(geneRow("GGYYHX", cast = WARM_CAST)))

        assertEquals(listOf(true, true, true, true, true, false), row.map { it.isBeneficial })
    }

    // ------------------------------------------------------------- rejection

    /**
     * A partial answer is worse than no answer: the missing slots would be read
     * as though they did not exist and the wrong genome drives a wrong plan.
     */
    @Test
    fun aRowRunningOffTheFrameIsRejected() {
        // Four whole boxes, a sliver of the fifth, the sixth entirely off-frame.
        val frame = geneRow("GGGYYY", originX = FRAME_WIDTH - 4 * BOX_PITCH - 30)

        assertNull(detector.detectRow(frame))
    }

    @Test
    fun aRowOfOnlyFiveBoxesIsRejected() {
        assertNull(detector.detectRow(geneRow("GGYYH")))
    }

    @Test
    fun anEmptySceneIsRejected() {
        assertNull(detector.detectRow(geneRow(pattern = "", noise = NOISE)))
    }

    // ------------------------------------------------------------ robustness

    /**
     * A real screenshot is full of other coloured rectangles. The bars are
     * thrown out on aspect, but the two gene-sized squares are indistinguishable
     * from a slot on their own and reach the row search; only the regularity
     * test — one horizontal line, even spacing, matching heights — tells them
     * apart from the row.
     */
    @Test
    fun distractorUiDoesNotHideTheRow() {
        val frame = geneRow("GGYYHX") {
            bar(left = 300, top = 50, barWidth = 200, barHeight = 18, isBeneficial = true)
            bar(left = 60, top = 100, barWidth = 220, barHeight = 16, isBeneficial = false)
            geneBox(left = 150, top = 380, boxWidth = BOX_WIDTH, boxHeight = BOX_HEIGHT,
                isBeneficial = false)
            geneBox(left = 470, top = 370, boxWidth = BOX_WIDTH, boxHeight = BOX_HEIGHT,
                isBeneficial = false)
        }

        val row = assertRow("GGYYHX", detector.detectRow(frame))

        // The distractors sit far above and below; every hit is on the real row.
        row.forEachIndexed { index, box ->
            assertEquals(ORIGIN_X + index * BOX_PITCH, box.left)
            assertEquals(ORIGIN_Y, box.top)
        }
    }

    @Test
    fun boxesComeBackOrderedLeftToRight() {
        val row = assertRow("GYHWXG", detector.detectRow(geneRow("GYHWXG", jitter = JITTER)))

        assertEquals(row.sortedBy { it.left }, row)
    }

    // -------------------------------------------------------------- fixtures

    /**
     * A dark frame holding one row of gene boxes, plus whatever [decorate]
     * paints around it.
     */
    private fun geneRow(
        pattern: String,
        boxWidth: Int = BOX_WIDTH,
        boxHeight: Int = BOX_HEIGHT,
        gap: Int = BOX_GAP,
        originX: Int = ORIGIN_X,
        originY: Int = ORIGIN_Y,
        jitter: Int = 0,
        noise: Int = 0,
        cast: ColourCast = NO_CAST,
        decorate: Scene.() -> Unit = {},
    ): GeneFrame {
        val random = Random(SEED)
        val scene = Scene(FRAME_WIDTH, FRAME_HEIGHT)
        pattern.forEachIndexed { index, symbol ->
            scene.geneBox(
                left = originX + index * (boxWidth + gap) + random.jitterBy(jitter),
                top = originY + random.jitterBy(jitter),
                boxWidth = boxWidth,
                boxHeight = boxHeight,
                isBeneficial = gene(symbol).isBeneficial,
            )
        }
        scene.decorate()
        return scene.frame(cast, noise, random)
    }

    private fun assertRow(pattern: String, detected: List<GeneBox>?): List<GeneBox> {
        val row = assertNotNull(detected, "Expected a full row for $pattern")

        assertEquals(Gene.SLOTS, row.size)
        assertEquals(pattern.map { gene(it).isBeneficial }, row.map { it.isBeneficial })
        assertTrue(row.zipWithNext().all { (left, right) -> left.left < right.left })
        assertTrue(row.zipWithNext().all { (left, right) -> left.centreX < right.centreX })
        return row
    }

    private fun gene(symbol: Char): Gene =
        Gene.fromSymbol(symbol) ?: error("Not a gene: $symbol")
}

/**
 * A painter's canvas of plain RGB channels; the colour cast and the sensor
 * noise are folded in once, at [frame], so a scene is described in the colours
 * the panel actually uses.
 */
private class Scene(val width: Int, val height: Int) {

    private val red = IntArray(width * height) { BACKGROUND.red }
    private val green = IntArray(width * height) { BACKGROUND.green }
    private val blue = IntArray(width * height) { BACKGROUND.blue }

    /**
     * One gene slot: a filled rectangle with a light glyph punched out of the
     * middle, so what the detector sees is a ring with a hole rather than a
     * solid block. That hole is what a real slot looks like, and it is what the
     * connected-component pass has to walk around.
     */
    fun geneBox(left: Int, top: Int, boxWidth: Int, boxHeight: Int, isBeneficial: Boolean) {
        fill(left, top, boxWidth, boxHeight, if (isBeneficial) GREEN_FILL else RED_FILL)
        val margin = max(GLYPH_MIN_MARGIN, min(boxWidth, boxHeight) / GLYPH_MARGIN_DIVISOR)
        fill(left + margin, top + margin, boxWidth - 2 * margin, boxHeight - 2 * margin, GLYPH)
    }

    /** A solid slab of chrome — no glyph, and far too wide to be a gene slot. */
    fun bar(left: Int, top: Int, barWidth: Int, barHeight: Int, isBeneficial: Boolean) {
        fill(left, top, barWidth, barHeight, if (isBeneficial) GREEN_FILL else RED_FILL)
    }

    fun frame(cast: ColourCast, noise: Int, random: Random): GeneFrame {
        val pixels = IntArray(width * height) { i ->
            val r = channel(red[i], cast.red, noise, random)
            val g = channel(green[i], cast.green, noise, random)
            val b = channel(blue[i], cast.blue, noise, random)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return GeneFrame(width, height, pixels)
    }

    /** Clipped, so a row may legitimately run off the edge of the frame. */
    private fun fill(left: Int, top: Int, rectWidth: Int, rectHeight: Int, colour: Colour) {
        for (y in max(0, top) until min(height, top + rectHeight)) {
            for (x in max(0, left) until min(width, left + rectWidth)) {
                val i = y * width + x
                red[i] = colour.red
                green[i] = colour.green
                blue[i] = colour.blue
            }
        }
    }

    private fun channel(value: Int, scale: Double, noise: Int, random: Random): Int {
        val tinted = (value * scale).toInt()
        val noisy = if (noise == 0) tinted else tinted + random.jitterBy(noise)
        return noisy.coerceIn(0, 255)
    }
}

private data class Colour(val red: Int, val green: Int, val blue: Int)

/** Per-channel multiplier standing in for the light the frame was shot under. */
private data class ColourCast(val red: Double, val green: Double, val blue: Double)

private fun Random.jitterBy(range: Int): Int =
    if (range == 0) 0 else nextInt(-range, range + 1)

private val BACKGROUND = Colour(12, 12, 14)
private val GREEN_FILL = Colour(46, 120, 64)
private val RED_FILL = Colour(150, 52, 44)
private val GLYPH = Colour(235, 235, 230)

private val NO_CAST = ColourCast(1.0, 1.0, 1.0)
private val WARM_CAST = ColourCast(1.18, 0.98, 0.86)

private const val FRAME_WIDTH = 640
private const val FRAME_HEIGHT = 480

private const val BOX_WIDTH = 40
private const val BOX_HEIGHT = 46
private const val BOX_GAP = 14
private const val BOX_PITCH = BOX_WIDTH + BOX_GAP
private const val ORIGIN_X = 80
private const val ORIGIN_Y = 200

private const val SMALL_BOX_WIDTH = 26
private const val SMALL_BOX_HEIGHT = 30
private const val SMALL_BOX_GAP = 10

private const val LARGE_BOX_WIDTH = 70
private const val LARGE_BOX_HEIGHT = 80
private const val LARGE_BOX_GAP = 22

/**
 * A letter fills most of its slot, so the ring left around it is thin. Drawing
 * a smaller glyph would leave the hole too short to reach the detector's
 * height filter, and a mask that wrongly painted it would go unnoticed here.
 */
private const val GLYPH_MIN_MARGIN = 3
private const val GLYPH_MARGIN_DIVISOR = 6

private const val JITTER = 4
private const val NOISE = 10
private const val SEED = 7
