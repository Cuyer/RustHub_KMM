package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A store's ring eases from the level it shows to a new one instead of jumping. */
class LevelAnimatorTest {

    private val ms = 1_000_000L
    private val animator = LevelAnimator(durationNanos = 300 * ms)

    @Test
    fun `a store seen for the first time shows its level at once`() {
        animator.retarget(mapOf("b" to 40), nowNanos = 0)

        assertEquals(40f, animator.level("b", nowNanos = 0))
        assertFalse(animator.isAnimating(nowNanos = 0))
    }

    @Test
    fun `a new level is reached over the duration, from the level shown`() {
        animator.retarget(mapOf("b" to 40), nowNanos = 0)
        animator.retarget(mapOf("b" to 70), nowNanos = 1_000 * ms)

        assertEquals(40f, animator.level("b", nowNanos = 1_000 * ms))
        assertEquals(55f, animator.level("b", nowNanos = 1_150 * ms))
        assertEquals(70f, animator.level("b", nowNanos = 1_300 * ms))
        assertEquals(70f, animator.level("b", nowNanos = 5_000 * ms))
    }

    @Test
    fun `a change mid-way starts from where the ring is`() {
        animator.retarget(mapOf("b" to 0), nowNanos = 0)
        animator.retarget(mapOf("b" to 100), nowNanos = 0)
        animator.retarget(mapOf("b" to 20), nowNanos = 150 * ms)

        assertEquals(50f, animator.level("b", nowNanos = 150 * ms))
        assertEquals(35f, animator.level("b", nowNanos = 300 * ms))
        assertEquals(20f, animator.level("b", nowNanos = 450 * ms))
    }

    @Test
    fun `it animates until every store has arrived`() {
        animator.retarget(mapOf("a" to 10, "b" to 10), nowNanos = 0)
        animator.retarget(mapOf("a" to 10, "b" to 90), nowNanos = 100 * ms)

        assertTrue(animator.isAnimating(nowNanos = 300 * ms))
        assertFalse(animator.isAnimating(nowNanos = 400 * ms))
    }

    @Test
    fun `the same level again does not restart the move`() {
        animator.retarget(mapOf("b" to 0), nowNanos = 0)
        animator.retarget(mapOf("b" to 60), nowNanos = 0)
        animator.retarget(mapOf("b" to 60), nowNanos = 150 * ms)

        assertEquals(60f, animator.level("b", nowNanos = 300 * ms))
    }

    @Test
    fun `a store that is gone is forgotten`() {
        animator.retarget(mapOf("b" to 40), nowNanos = 0)
        animator.retarget(emptyMap<String, Int>(), nowNanos = 10 * ms)

        assertNull(animator.level("b", nowNanos = 10 * ms))
        animator.retarget(mapOf("b" to 80), nowNanos = 20 * ms)
        assertEquals(80f, animator.level("b", nowNanos = 20 * ms))
    }
}
