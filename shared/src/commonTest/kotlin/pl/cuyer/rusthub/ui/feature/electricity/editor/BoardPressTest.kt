package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardPressTest {

    private val start = Offset(100f, 100f)

    // Down at 1 000 ms, with a 500 ms long-press timeout and an 8 px touch slop.
    private fun press() = BoardPress(start = start, downAt = 1_000L, timeout = 500L, slop = 8f)

    @Test
    fun `a finger that trembles under the slop is held once the timeout has passed`() {
        val press = press()
        assertFalse(press.moved(Offset(102f, 99f), uptime = 1_200L))
        assertFalse(press.moved(Offset(99f, 101f), uptime = 1_499L))
        assertTrue(press.moved(Offset(101f, 100f), uptime = 1_508L))
        assertTrue(press.tapping)
    }

    @Test
    fun `the hold is due only once`() {
        val press = press()
        assertTrue(press.moved(Offset(101f, 100f), uptime = 1_600L))
        assertFalse(press.moved(Offset(100f, 101f), uptime = 1_700L))
        assertFalse(press.timedOut())
        assertFalse(press.due(1_800L))
    }

    @Test
    fun `a quiet finger is held when the wait runs out`() {
        val press = press()
        assertEquals(500L, press.wait(1_000L))
        assertTrue(press.timedOut())
        assertNull(press.wait(1_500L))
    }

    @Test
    fun `the wait counts down from the last event`() = assertEquals(120L, press().wait(1_380L))

    @Test
    fun `a release past the timeout is a hold`() {
        val press = press()
        assertFalse(press.due(1_499L))
        assertTrue(press.due(1_520L))
    }

    @Test
    fun `a finger that leaves the slop drags and is never held`() {
        val press = press()
        assertFalse(press.moved(Offset(110f, 100f), uptime = 1_100L))
        assertFalse(press.tapping)
        assertFalse(press.moved(Offset(110f, 101f), uptime = 1_600L))
        assertNull(press.wait(1_600L))
        assertFalse(press.timedOut())
    }

    @Test
    fun `a second finger ends the tap and its hold`() {
        val press = press()
        press.cancel()
        assertFalse(press.tapping)
        assertFalse(press.moved(start, uptime = 1_600L))
        assertNull(press.wait(1_000L))
    }
}
