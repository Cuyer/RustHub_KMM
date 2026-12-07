package pl.cuyer.rusthub.ui.designsystem

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppShimmerHostTest {
    // Catches the shared shimmer animating with no placeholder on screen (a frame on every
    // vsync for the app's whole life) or stopping while one is still visible.
    @Test
    fun staysActiveUntilTheLastPlaceholderLeaves() {
        val host = AppShimmerHost()
        assertFalse(host.isActive)

        host.acquire()
        host.acquire()
        host.release()
        assertTrue(host.isActive)

        host.release()
        assertFalse(host.isActive)
    }
}
