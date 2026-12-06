package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer

@Immutable
data class ConsoleServerState(
    val query: ConsoleQuery = ConsoleQuery(),
    /** The server whose details sheet is open. */
    val selected: ConsoleServer? = null,
    val isFilterSheetOpen: Boolean = false,
    val followOverrides: Map<String, Boolean> = emptyMap(),
    val followsInProgress: Set<String> = emptySet(),
    val wipeAlertPrompt: ConsoleWipeAlertPrompt? = null,
    val followRevision: Int = 0,
) {
    /** Filter dimensions set in the sheet; the search box is not one. */
    val activeFiltersCount: Int
        get() = with(query) { listOf(region, platform, official, teamLimit, pve).count { it != null } }
}
