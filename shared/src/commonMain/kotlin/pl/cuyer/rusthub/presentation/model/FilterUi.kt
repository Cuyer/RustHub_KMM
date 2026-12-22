@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.Difficulty
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.Maps
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.WipeSchedule
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.util.StringProvider
import kotlin.time.ExperimentalTime

@Immutable
data class FilterUi(
    val lists: ImmutableList<FilterDropdownOption> = persistentListOf(),
    val checkboxes: ImmutableList<FilterCheckboxOption> = persistentListOf(),
    val ranges: ImmutableList<FilterRangeOption> = persistentListOf(),
    val filter: ServerFilter = ServerFilter.ALL,
    val sort: FilterSortOption = FilterSortOption(),
    val serverType: FilterServerTypeUi = FilterServerTypeUi(),
    val activeChips: ImmutableList<ActiveFilterUi> = persistentListOf(),
)

/**
 * Recomputes the render-ready collections derived from the raw selections:
 * the "Active filters" chip row and the server-type selection index. Every
 * path that changes [FilterUi.lists], [FilterUi.checkboxes], [FilterUi.ranges]
 * or [FilterUi.sort] must pass its result through this — hosts render
 * [FilterUi.activeChips] and [FilterUi.serverType] as-is and never rebuild
 * them.
 */
fun FilterUi.withDerivedUi(): FilterUi = copy(
    serverType = serverType.copy(selectedIndex = serverTypeSelectedIndex()),
    activeChips = buildActiveChips(),
)

/**
 * [FilterUi.checkboxes] order is load-bearing. Official and modded are one
 * question (the server-type control), so checking one clears the other;
 * verified is a separate question and never touches them.
 */
internal const val CHECKBOX_OFFICIAL = 0
internal const val CHECKBOX_MODDED = 1
internal const val CHECKBOX_VERIFIED = 2

/** Where [FilterUi.ranges] holds the ranking cap. */
internal const val RANGE_RANKING = 2

/** The ranking cap narrows browsing every server only; the lists a player follows ignore it. */
internal val FilterUi.isRankingCapped: Boolean
    get() = filter == ServerFilter.ALL

/**
 * These checkboxes with [index] set to [isChecked] and the server-type rule
 * applied, or null when that changes nothing (already set, or no such box).
 */
internal fun List<FilterCheckboxOption>.withCheckbox(
    index: Int,
    isChecked: Boolean,
): ImmutableList<FilterCheckboxOption>? {
    val option = getOrNull(index) ?: return null
    if (option.isChecked == isChecked) return null
    val updated = toMutableList()
    updated[index] = option.copy(isChecked = isChecked)
    if (isChecked) {
        val exclusive = when (index) {
            CHECKBOX_OFFICIAL -> CHECKBOX_MODDED
            CHECKBOX_MODDED -> CHECKBOX_OFFICIAL
            else -> null
        }
        exclusive?.let { other -> updated.getOrNull(other)?.let { updated[other] = it.copy(isChecked = false) } }
    }
    return updated.toImmutableList()
}

/** The query's `verified`: true when the box is checked, otherwise unset. */
internal fun List<FilterCheckboxOption>.verifiedSelection(): Boolean? =
    true.takeIf { getOrNull(CHECKBOX_VERIFIED)?.isChecked == true }

private fun FilterUi.serverTypeSelectedIndex(): Int {
    val official = checkboxes.getOrNull(CHECKBOX_OFFICIAL)?.isChecked == true
    val modded = checkboxes.getOrNull(CHECKBOX_MODDED)?.isChecked == true
    return when {
        modded -> 2
        official -> 1
        else -> 0
    }
}

private fun FilterUi.buildActiveChips(): ImmutableList<ActiveFilterUi> = buildList {
    lists.forEachIndexed { index, opt ->
        val selected = opt.selectedIndex ?: return@forEachIndexed
        val label = opt.options.getOrNull(selected) ?: return@forEachIndexed
        add(ActiveFilterUi("list-$index", label, ServerAction.OnDropdownChange(index, null)))
    }
    sort.selected.forEach { optionIndex ->
        val label = sort.options.getOrNull(optionIndex) ?: return@forEach
        val remove = ServerAction.OnSortToggle(optionIndex).takeIf { optionIndex != DEFAULT_SORT }
        add(ActiveFilterUi("sort-$optionIndex", label, remove))
    }
    checkboxes.forEachIndexed { index, checkbox ->
        if (checkbox.isChecked) {
            add(
                ActiveFilterUi(
                    "checkbox-$index",
                    checkbox.label,
                    ServerAction.OnCheckboxChange(index, false),
                )
            )
        }
    }
    ranges.forEachIndexed { index, range ->
        val value = range.value
        val isInForce = index != RANGE_RANKING || isRankingCapped
        if (value != null && value != 0 && isInForce) {
            // The chip the player tapped, by its own name — "Solo" rather than
            // "Group limit: 1", and "Top 500" rather than "Max ranking: 500".
            // A value with no bucket can still arrive from a filter saved
            // before the ladders existed, so the raw reading stays as the
            // fallback rather than the chip vanishing.
            val label = range.buckets.firstOrNull { it.value == value }?.label
                ?: "${range.label}: $value"
            add(
                ActiveFilterUi(
                    "range-$index",
                    label,
                    ServerAction.OnRangeChange(index, null),
                )
            )
        }
    }
}.toImmutableList()

/**
 * Whether the state the "Wiping soon" chip stands for is in effect: every
 * server, soonest wipe first. The chip row highlights it instead of a tab
 * while this holds.
 */
fun FilterUi.wipingSoonActive(): Boolean =
    filter == ServerFilter.ALL && Order.selectable.indexOf(Order.NEXT_WIPE) in sort.selected

@Immutable
internal data class ServerTypeFilterSelection(
    val official: Boolean?,
    val modded: Boolean?,
) {
    val officialChecked: Boolean
        get() = official == true

    val moddedChecked: Boolean
        get() = modded == true
}

internal fun normalizeServerTypeFilters(
    official: Boolean?,
    modded: Boolean?,
): ServerTypeFilterSelection {
    val moddedSelected = modded == true
    val officialSelected = official == true && !moddedSelected
    return ServerTypeFilterSelection(
        official = true.takeIf { officialSelected },
        modded = true.takeIf { moddedSelected },
    )
}

/**
 * The query these picks stand for. Until the filter options arrive, or for as long as the phone is
 * offline, only the tab and the sort can be picked; the rest then stays as it was [saved].
 */
fun FilterUi.toDomain(
    stringProvider: StringProvider,
    saved: ServerQuery? = null,
): ServerQuery {
    // Sort options mirror Order.selectable, so an index maps straight back. The default sort is
    // sent as no sort at all, which is how the backend knows it.
    val orders = sort.selected
        .filterNot { it == DEFAULT_SORT }
        .mapNotNull { Order.selectable.getOrNull(it) }
    if (lists.isEmpty()) {
        return (saved ?: ServerQuery.Default).copy(orders = orders, filter = filter)
    }

    val selectedMap = lists.getOrNull(0)?.let { it.options.getOrNull(it.selectedIndex ?: -1) }
    val selectedFlag = lists.getOrNull(1)?.let { it.options.getOrNull(it.selectedIndex ?: -1) }
    val selectedRegion = lists.getOrNull(2)?.let { it.options.getOrNull(it.selectedIndex ?: -1) }
    val selectedDifficulty = lists.getOrNull(3)?.let { it.options.getOrNull(it.selectedIndex ?: -1) }
    val selectedWipeSchedule = lists.getOrNull(4)?.let { it.options.getOrNull(it.selectedIndex ?: -1) }

    val serverTypeFilters = normalizeServerTypeFilters(
        official = checkboxes.getOrNull(CHECKBOX_OFFICIAL)?.isChecked,
        modded = checkboxes.getOrNull(CHECKBOX_MODDED)?.isChecked,
    )

    val playerCountRaw = ranges.getOrNull(0)?.value?.toLong()
    val playerCount = if (playerCountRaw == 0L) null else playerCountRaw
    val groupLimitRaw = ranges.getOrNull(1)?.value?.toLong()
    val groupLimit = if (groupLimitRaw == 0L) null else groupLimitRaw
    val rankingRaw = ranges.getOrNull(RANGE_RANKING)?.value?.toLong()
    val ranking = if (rankingRaw == 0L) null else rankingRaw

    return ServerQuery(
        map = selectedMap?.let { Maps.fromDisplayName(it) },
        flag = selectedFlag?.let { Flag.fromDisplayName(it) },
        region = selectedRegion?.let { Region.fromDisplayName(it, stringProvider) },
        difficulty = selectedDifficulty?.let { Difficulty.fromDisplayName(it) },
        wipeSchedule = selectedWipeSchedule?.let { WipeSchedule.fromDisplayName(it, stringProvider) },
        orders = orders,
        official = serverTypeFilters.official,
        modded = serverTypeFilters.modded,
        verified = checkboxes.verifiedSelection(),
        playerCount = playerCount,
        groupLimit = groupLimit,
        ranking = ranking,
        filter = filter
    )
}

/** How many filters the player set. Last wipe and the top 500, which the list opens on, are none. */
fun FilterUi.activeFiltersCount(): Int {
    val dropdownCount = lists.count { it.selectedIndex != null  && it.selectedIndex != -1}
    val checkboxCount = checkboxes.count { it.isChecked }
    val rangeCount = ranges.withIndex().count { (index, range) ->
        val value = range.value ?: 0
        val isPicked = index != RANGE_RANKING ||
            (isRankingCapped && value.toLong() != ServerQuery.Default.ranking)
        value != 0 && isPicked
    }
    val sortCount = sort.selected.count { it != DEFAULT_SORT }
    return dropdownCount + checkboxCount + rangeCount + sortCount
}
