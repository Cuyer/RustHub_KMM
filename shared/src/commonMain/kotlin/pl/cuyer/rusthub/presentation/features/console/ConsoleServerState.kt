package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ConsoleQuery

@Immutable
data class ConsoleServerState(
    val query: ConsoleQuery = ConsoleQuery(),
    val isFilterSheetOpen: Boolean = false,
    val followOverrides: Map<String, Boolean> = emptyMap(),
    val followsInProgress: Set<String> = emptySet(),
    val wipeAlertPrompt: ConsoleWipeAlertPrompt? = null,
    /** "Wiping soon" appears only once the backend has enough wipe history behind it. */
    val wipingSoonAvailable: Boolean = false,
) {
    /** Filter dimensions set in the sheet; the search box is not one. */
    val activeFiltersCount: Int
        get() = with(query) { listOf(region, platform, official, teamLimit, pve).count { it != null } }
}
