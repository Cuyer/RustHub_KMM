package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class FilterDropdownOption(
    val label: String,
    val options: List<String>,
    val selectedIndex: Int?
)

@Serializable
@Immutable
data class FilterCheckboxOption(
    val label: String,
    val isChecked: Boolean
)

@Serializable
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
@Serializable
@Immutable
data class FilterSortOption(
    val label: String = "",
    val options: List<String> = emptyList(),
    val selected: List<Int> = emptyList(),
)
