package pl.cuyer.rusthub.ui.feature.console

import pl.cuyer.rusthub.domain.model.ConsoleListTab
import kotlin.test.Test
import kotlin.test.assertEquals

class ConsoleListEmptyStateTest {

    @Test
    fun offlineEmptyFavouritesShowsTheOfflineCopy() {
        // Offline, an empty Favourites tab says nothing about what the player follows:
        // the cache simply has no rows for it, so the offline copy has to win.
        assertEquals(
            ConsoleListEmpty.OFFLINE,
            consoleListEmpty(tab = ConsoleListTab.FAVOURITES, isConnected = false),
        )
    }

    @Test
    fun onlineEmptyFavouritesShowsNoFollows() {
        assertEquals(
            ConsoleListEmpty.NO_FOLLOWS,
            consoleListEmpty(tab = ConsoleListTab.FAVOURITES, isConnected = true),
        )
    }

    @Test
    fun onlineEmptyAllShowsNoResults() {
        assertEquals(
            ConsoleListEmpty.NO_RESULTS,
            consoleListEmpty(tab = ConsoleListTab.ALL, isConnected = true),
        )
    }
}
