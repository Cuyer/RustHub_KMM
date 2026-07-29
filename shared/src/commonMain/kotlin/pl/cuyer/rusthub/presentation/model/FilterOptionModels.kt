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
 * The multi-select sort chips. [options] mirrors `Order.entries`, so a value in
 * [selected] is an `Order` ordinal; the list keeps the sequence the user picked
 * the chips in, because that sequence is the sort priority sent to the API.
 */
@Serializable
@Immutable
data class FilterSortOption(
    val label: String = "",
    val options: List<String> = emptyList(),
    val selected: List<Int> = emptyList(),
)
