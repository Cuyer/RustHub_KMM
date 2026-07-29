package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.presentation.model.FilterUi

/**
 * One removable chip in the filter sheet's "Active" row, fully prepared by the
 * ViewModel: the host only renders [label] and dispatches [removeAction] on
 * tap, it never derives which filters are active.
 *
 * [id] keys the chip composables. Labels are not usable as keys — a country
 * and a map can share a display name — while group + index cannot collide.
 */
@Immutable
data class ActiveFilterUi(
    val id: String,
    val label: String,
    val removeAction: ServerAction,
)

/**
 * Flattens every active selection into chips, in the sheet's section order:
 * dropdowns, sort keys, checkboxes, ranges. [pl.cuyer.rusthub.presentation.features.server.ServerState.activeFiltersCount]
 * is the size of this list, so the badge on the filter button always matches
 * the chips the sheet will show.
 */
fun FilterUi.toActiveFilterChips(): ImmutableList<ActiveFilterUi> = buildList {
    lists.forEachIndexed { index, option ->
        val selected = option.selectedIndex ?: return@forEachIndexed
        val label = option.options.getOrNull(selected) ?: return@forEachIndexed
        add(
            ActiveFilterUi(
                id = "list-$index",
                label = label,
                removeAction = ServerAction.OnDropdownChange(index, null),
            )
        )
    }
    sort.selected.forEach { optionIndex ->
        val label = sort.options.getOrNull(optionIndex) ?: return@forEach
        add(
            ActiveFilterUi(
                id = "sort-$optionIndex",
                label = label,
                removeAction = ServerAction.OnSortToggle(optionIndex),
            )
        )
    }
    checkboxes.forEachIndexed { index, checkbox ->
        if (!checkbox.isChecked) return@forEachIndexed
        add(
            ActiveFilterUi(
                id = "checkbox-$index",
                label = checkbox.label,
                removeAction = ServerAction.OnCheckboxChange(index, false),
            )
        )
    }
    ranges.forEachIndexed { index, range ->
        val value = range.value
        if (value == null || value == 0) return@forEachIndexed
        add(
            ActiveFilterUi(
                id = "range-$index",
                label = "${range.label}: $value",
                removeAction = ServerAction.OnRangeChange(index, null),
            )
        )
    }
}.toImmutableList()
