package pl.cuyer.rusthub.ui.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals

class ServerListItemOverlineTest {
    @Test
    fun statusShowsWhenNoOverlineIsGiven() {
        assertEquals("Online", serverListItemOverline(statusText = "Online", overline = null))
    }

    @Test
    fun overlineReplacesStatus() {
        assertEquals("Europe", serverListItemOverline(statusText = "Online", overline = "Europe"))
    }
}
