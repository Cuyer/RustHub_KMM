package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.ServerFilter

@Immutable
sealed interface ServerAction {
    @Immutable
    data class OnServerClick(val id: Long, val name: String) : ServerAction
    @Immutable
    data class OnLongServerClick(val ipAddress: String?) : ServerAction

    /**
     * The follow control on a list row.
     *
     * Following used to cost a detail-screen visit and a trip through the
     * overflow menu, which all but nobody made. [isFollowing] is the state the
     * row is showing, so the ViewModel does not have to re-read it.
     */
    @Immutable
    data class OnToggleFollow(
        val id: Long,
        val name: String,
        val isFollowing: Boolean,
    ) : ServerAction
    @Immutable
    data class OnSearch(val query: String) : ServerAction
    @Immutable
    data object OnRefresh : ServerAction
    @Immutable
    data object OnClearFilters: ServerAction
    @Immutable
    data object DeleteSearchQueries : ServerAction
    @Immutable
    data class DeleteSearchQueryByQuery(val query: String) : ServerAction
    @Immutable
    data object OnClearSearchQuery : ServerAction
    @Immutable
    data class OnError(val exception: Throwable): ServerAction
    @Immutable
    data class OnFilterChange(val filter: ServerFilter): ServerAction
    /** The "Wiping soon" chip, which is a sort rather than one of the tabs. */
    @Immutable
    data object OnWipingSoonSelected : ServerAction
    /** Toggles one of the sheet's sort chips; [index] indexes `Order.selectable`. */
    @Immutable
    data class OnSortToggle(val index: Int) : ServerAction
    @Immutable
    data class OnLanguageChange(val language: Language) : ServerAction
    @Immutable
    data class OnDropdownChange(val index: Int, val selectedIndex: Int?) : ServerAction
    @Immutable
    data class OnCheckboxChange(val index: Int, val isChecked: Boolean) : ServerAction
    @Immutable
    data class OnRangeChange(val index: Int, val value: Int?) : ServerAction
    @Immutable
    data object RefreshOptions : ServerAction
    @Immutable
    data object OnScrollConsumed : ServerAction
}
