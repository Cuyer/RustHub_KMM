package pl.cuyer.rusthub.data.farming

/**
 * One camera frame as packed ARGB pixels, row-major from the top-left.
 *
 * Deliberately a plain buffer rather than a platform bitmap: everything that
 * decides what the picture says lives in `commonMain` and is unit-testable on
 * the JVM, leaving each platform responsible only for handing over pixels.
 */
class GeneFrame(
    val width: Int,
    val height: Int,
    val pixels: IntArray,
) {
    init {
        require(width > 0 && height > 0) { "Frame must have a positive size" }
        require(pixels.size == width * height) {
            "Expected ${width * height} pixels, got ${pixels.size}"
        }
    }

    fun red(index: Int): Int = (pixels[index] shr 16) and 0xFF

    fun green(index: Int): Int = (pixels[index] shr 8) and 0xFF

    fun blue(index: Int): Int = pixels[index] and 0xFF

    /** Perceptual-ish luminance, integer only; used to separate glyph from fill. */
    fun luminance(index: Int): Int {
        val p = pixels[index]
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        return (r * 77 + g * 151 + b * 28) shr 8
    }
}
