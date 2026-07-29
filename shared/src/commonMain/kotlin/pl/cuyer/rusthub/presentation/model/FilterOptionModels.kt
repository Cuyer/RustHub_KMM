package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.presentation.features.server.ServerAction

@Immutable
data class FilterDropdownOption(
    val label: String,
    val options: ImmutableList<String>,
    val selectedIndex: Int?
)

@Immutable
data class FilterCheckboxOption(
    val label: String,
    val isChecked: Boolean
)

@Immutable
data class FilterRangeOption(
    val label: String,
    val max: Int,
    val value: Int?
)

/**
 * The multi-select sort chips. [options] mirrors `Order.selectable`, so a value
 * in [selected] is an index into that list; the sequence the user picked the
 * chips in is kept, because it is the sort priority sent to the API. An empty
 * selection is the backend's default sort (last wipe).
 */
@Immutable
data class FilterSortOption(
    val label: String = "",
    val options: ImmutableList<String> = persistentListOf(),
    val selected: ImmutableList<Int> = persistentListOf(),
)

/**
 * One chip in the sheet's "Active filters" row: the label to render and the
 * action that clears the underlying filter. Built in the presentation layer
 * (see [FilterUi.withDerivedUi]) so hosts only render and dispatch. [key] is
 * unique per filter dimension, so hosts can use it directly as a lazy-list
 * key even when two selections share a display label.
 */
@Immutable
data class ActiveFilterUi(
    val key: String,
    val label: String,
    val removeAction: ServerAction,
)

/**
 * The single-select server-type group (All / Official / Modded). [options] is
 * localized once by the mapper; [selectedIndex] is derived from the checkbox
 * state in [FilterUi.withDerivedUi], so hosts render it without re-deriving.
 */
@Immutable
data class FilterServerTypeUi(
    val options: ImmutableList<String> = persistentListOf(),
    val selectedIndex: Int = 0,
)
