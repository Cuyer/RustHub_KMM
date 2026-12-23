package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.Order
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

/**
 * One chip in a range filter's row: what it reads as, and the value it sets.
 *
 * The ladder a filter offers is built once by the mapper (see [FilterBuckets]),
 * because the ceiling it is cut against comes from the server and the labels
 * need localizing. Hosts render these as-is and never derive their own.
 */
@Immutable
data class FilterBucketOption(
    val label: String,
    val value: Int,
)

/**
 * A bounded numeric filter, offered as [buckets] rather than a continuous range.
 *
 * [max] is the server-reported ceiling and stays the value that means "no
 * limit"; [value] is the current selection, `null` or `0` when the filter is
 * off. A slider over these was unusable in practice — ranking runs to nearly
 * 20,000 and group limit to 999,999, so a drag of one pixel moved the filter by
 * hundreds — and every value a player actually wants is one of a handful of
 * round numbers.
 */
@Immutable
data class FilterRangeOption(
    val label: String,
    val max: Int,
    val value: Int?,
    val buckets: ImmutableList<FilterBucketOption> = persistentListOf(),
)

/**
 * The multi-select sort chips. [options] mirrors `Order.selectable`, so a value
 * in [selected] is an index into that list; the sequence the user picked the
 * chips in is kept, because it is the sort priority sent to the API. While none
 * is picked, [selected] is the backend's default sort (last wipe) on its own.
 */
@Immutable
data class FilterSortOption(
    val label: String = "",
    val options: ImmutableList<String> = persistentListOf(),
    val selected: ImmutableList<Int> = persistentListOf(DEFAULT_SORT),
)

/** The chip of the sort the backend uses when none is sent. */
internal val DEFAULT_SORT: Int = Order.selectable.indexOf(Order.WIPE)

/** This selection with the default sort put in when it is empty and left out when it is not. */
internal fun List<Int>.orDefaultSort(): ImmutableList<Int> =
    filterNot { it == DEFAULT_SORT }.ifEmpty { listOf(DEFAULT_SORT) }.toImmutableList()

/** The selection after a tap on the chip at [index]. */
internal fun FilterSortOption.toggled(index: Int): FilterSortOption = copy(
    selected = when (index) {
        DEFAULT_SORT -> emptyList()
        in selected -> selected - index
        // Appending keeps the pick order — it is the sort priority.
        else -> selected + index
    }.orDefaultSort()
)

/**
 * One chip in the sheet's "Active filters" row: the label to render and the
 * action that clears the underlying filter, null for the default sort, which
 * nothing can take away. Built in the presentation layer
 * (see [FilterUi.withDerivedUi]) so hosts only render and dispatch. [key] is
 * unique per filter dimension, so hosts can use it directly as a lazy-list
 * key even when two selections share a display label.
 */
@Immutable
data class ActiveFilterUi(
    val key: String,
    val label: String,
    val removeAction: ServerAction?,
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
