package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.SearchQueryUi

@Immutable
data class ServerState(
    val filters: FilterUi? = null,
    val language: Language = Language.ENGLISH,
    val searchQueries: ImmutableList<SearchQueryUi> = persistentListOf(),
    val selectedFilter: ServerFilter = ServerFilter.ALL,
    /**
     * Whether the "Wiping soon" preset state (All tab + next-wipe sort) is in
     * effect. Separate from [selectedFilter] because it is a sort, not a tab —
     * the chip row renders the two as one single-select group, highlighting
     * this instead of a tab while it holds.
     */
    val wipingSoonActive: Boolean = false,
    val activeFiltersCount: Int = 0,
    val isLoadingFilters: Boolean = true,
    val isRefreshing: Boolean = false,
    val query: String = "",
    val isConnected: Boolean = true,
    val scrollToIndex: Int? = null,
    val resultCount: Int? = null,
    val forceWipe: ForceWipeUi? = null,
    /**
     * Whether the monthly force-wipe reminder would actually show: the stored
     * preference AND the OS permission. Null until both have been read, so
     * the bell on the countdown card never flashes the wrong state first.
     */
    val forceWipeReminderArmed: Boolean? = null,
    /** The first-follow "Get the wipe alert" sheet, while it is up. */
    val wipeAlertPrompt: WipeAlertPrompt? = null,
)

/**
 * Countdown to the monthly force wipe, shown above the server list.
 *
 * Pre-formatted in the ViewModel so both platform hosts render the same
 * strings and neither needs date-formatting logic.
 */
@Immutable
data class ForceWipeUi(
    /** The whole figure, e.g. "18d 10h 55m" - what a screen reader is given. */
    val countdown: String,
    /**
     * The same figure one unit per entry, e.g. ["18d", "10h", "55m"], so the
     * card can roll the minute on its own when only the minute changed instead
     * of re-rolling the whole string every tick.
     */
    val countdownSegments: ImmutableList<String> = persistentListOf(),
    val dateLabel: String,
    /**
     * How far through the current wipe cycle we are, `0f..1f`. Drives the rail
     * on the force-wipe banner — the "how deep into this wipe are we" question
     * the countdown alone cannot answer.
     */
    val cycleProgress: Float = 0f,
    /**
     * Inside the final day before the wipe, when the banner escalates from a
     * quiet readout to the loudest thing on the screen.
     */
    val isImminent: Boolean = false,
)
