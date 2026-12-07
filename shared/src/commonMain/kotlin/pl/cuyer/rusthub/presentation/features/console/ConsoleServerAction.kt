package pl.cuyer.rusthub.presentation.features.console

import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer

sealed interface ConsoleServerAction {
    data class OnSearch(val query: String) : ConsoleServerAction
    data object OnClearSearch : ConsoleServerAction
    /** The sheet's filters; the search name is kept from the current query. */
    data class OnFilterChange(val query: ConsoleQuery) : ConsoleServerAction
    data object OnOpenFilters : ConsoleServerAction
    data object OnDismissFilters : ConsoleServerAction
    /** Carries the row itself: the list is paged, so the view model holds no rows to look an id up in. */
    data class OnServerClick(val server: ConsoleServer) : ConsoleServerAction
    data class OnTabChange(val tab: ConsoleListTab) : ConsoleServerAction
    data class OnToggleFollow(val server: ConsoleServer) : ConsoleServerAction
    data object OnAcceptWipeAlertPrompt : ConsoleServerAction
    data object OnDismissWipeAlertPrompt : ConsoleServerAction
    data object OnRefresh : ConsoleServerAction
    /** A paging load failed; the screen reports it so the user hears about it once. */
    data class OnError(val exception: Throwable) : ConsoleServerAction
    data object DeleteSearchQueries : ConsoleServerAction
    data class DeleteSearchQueryByQuery(val query: String) : ConsoleServerAction
    data object OnScrollConsumed : ConsoleServerAction
}
