package pl.cuyer.rusthub.data.electricity.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.27: the game's `RFManager`. */
class RfRegistryTest {

    /** Records every `RFSignalUpdate` it hears. */
    private class Recorder : RfObject {
        val heard = mutableListOf<Boolean>()

        override fun rfSignalUpdate(on: Boolean) {
            heard += on
        }
    }

    @Test
    fun `a listener hears its frequency's state when it joins`() {
        val rf = RfRegistry()
        val onAir = Recorder()
        val silent = Recorder()
        rf.setBroadcasting(5, Recorder(), on = true)

        rf.listen(5, onAir)
        rf.listen(6, silent)

        assertEquals(listOf(true), onAir.heard)
        assertEquals(listOf(false), silent.heard)
    }

    @Test
    fun `listeners hear the first broadcaster start and the last one stop`() {
        val rf = RfRegistry()
        val listener = Recorder()
        val first = Recorder()
        val second = Recorder()
        rf.listen(5, listener)

        rf.setBroadcasting(5, first, on = true)
        rf.setBroadcasting(5, second, on = true)
        rf.setBroadcasting(5, first, on = false)
        val stillOn = rf.isActive(5)
        rf.setBroadcasting(5, second, on = false)

        assertEquals(listOf(false, true, false), listener.heard)
        assertTrue(stillOn)
        assertFalse(rf.isActive(5))
    }

    @Test
    fun `a listener that leaves hears off and nothing after`() {
        val rf = RfRegistry()
        val listener = Recorder()
        val broadcaster = Recorder()
        rf.setBroadcasting(5, broadcaster, on = true)
        rf.listen(5, listener)

        rf.unlisten(5, listener)
        rf.setBroadcasting(5, broadcaster, on = false)

        assertEquals(listOf(true, false), listener.heard)
    }

    @Test
    fun `joining twice is heard once`() {
        val rf = RfRegistry()
        val listener = Recorder()

        rf.listen(5, listener)
        rf.listen(5, listener)

        assertEquals(listOf(false), listener.heard)
    }
}
