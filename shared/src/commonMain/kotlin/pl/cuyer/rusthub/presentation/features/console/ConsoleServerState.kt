package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class ConsoleServerState(
    val query: ConsoleQuery = ConsoleQuery(),
    val isFilterSheetOpen: Boolean = false,
    val followOverrides: Map<String, Boolean> = emptyMap(),
    val followsInProgress: Set<String> = emptySet(),
    val wipeAlertPrompt: ConsoleWipeAlertPrompt? = null,
    /** "Wiping soon" appears only once the backend has enough wipe history behind it. */
    val wipingSoonAvailable: Boolean = false,
    /** Recommended appears only while the backend has enough real join evidence. */
    val recommendedAvailable: Boolean = false,
    val isConnected: Boolean = true,
    /** A pull to refresh is running; the list keeps showing the cached rows meanwhile. */
    val isRefreshing: Boolean = false,
    /** Recent searches, newest first. */
    val searchQueries: ImmutableList<SearchQueryUi> = persistentListOf(),
    /** Matches the backend reported for the current query; null while unknown. */
    val resultCount: Int? = null,
    /** Set when the query changes, so the new results open at the top; cleared once applied. */
    val scrollToIndex: Int? = null,
) {
    /** Filter dimensions set in the sheet; the search box is not one. */
    val activeFiltersCount: Int
        get() = with(query) { listOf(region, platform, official, teamLimit, pve).count { it != null } }
}
