package pl.cuyer.rusthub.data.electricity.engine

import kotlin.random.Random

/**
 * Kotlin's own `Random(seed)` (XorWow, seeded as `kotlin.random.Random(Int)` seeds it), with
 * a [copy] that continues the same sequence. A live simulation can then be copied with its
 * random state, and every draw, and so every golden row, stays what `Random(seed)` gives.
 *
 * Only [nextInt] and [nextBits] are overridden, as in the standard library, so every other
 * draw (`nextDouble`, ranges, `nextFloat`) is the base class's.
 */
class CopyableRandom private constructor(
    private var x: Int,
    private var y: Int,
    private var z: Int,
    private var w: Int,
    private var v: Int,
    private var addend: Int,
    discard: Boolean,
) : Random() {

    constructor(seed: Int) : this(
        x = seed,
        y = seed shr 31,
        z = 0,
        w = 0,
        v = seed.inv(),
        addend = (seed shl 10) xor ((seed shr 31) ushr 4),
        discard = true,
    )

    init {
        require((x or y or z or w or v) != 0) { "Initial state must have a non-zero element." }
        // As the standard library does: some seeds start with zeroes in the upper bits.
        if (discard) repeat(DISCARDED_DRAWS) { nextInt() }
    }

    /** A generator in this one's state: both then draw the same sequence. */
    fun copy(): CopyableRandom = CopyableRandom(x, y, z, w, v, addend, discard = false)

    override fun nextInt(): Int {
        var t = x
        t = t xor (t ushr 2)
        x = y
        y = z
        z = w
        val v0 = v
        w = v0
        t = (t xor (t shl 1)) xor v0 xor (v0 shl 4)
        v = t
        addend += ADDEND_STEP
        return t + addend
    }

    override fun nextBits(bitCount: Int): Int =
        nextInt().ushr(Int.SIZE_BITS - bitCount) and (-bitCount).shr(Int.SIZE_BITS - 1)

    private companion object {
        const val DISCARDED_DRAWS = 64
        const val ADDEND_STEP = 362437
    }
}
